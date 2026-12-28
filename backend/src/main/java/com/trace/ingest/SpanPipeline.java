package com.trace.ingest;

import com.trace.agg.SlidingWindowStats;
import com.trace.mq.MqSpanPublisher;
import com.trace.sim.Span;
import com.trace.store.SpanRepository;
import jakarta.annotation.PreDestroy;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;

/** 有界队列 + 消费者批量落库：队列满 → QueueFullException（舱壁 429）；消费者每 50ms 或 500 条刷一批 */
@Slf4j
@Component
public class SpanPipeline {

    public static class QueueFullException extends RuntimeException {
        public QueueFullException(String msg) { super(msg); }
    }

    private final SpanRepository repo;
    private final SlidingWindowStats windowStats;
    private final MqSpanPublisher mqPublisher;
    private final ArrayBlockingQueue<Span> queue;
    private final int threads;
    private ExecutorService consumers;
    private final AtomicLong enqueued = new AtomicLong();
    private final AtomicLong stored = new AtomicLong();
    private final AtomicLong rejected = new AtomicLong();
    private final AtomicLong batches = new AtomicLong();
    private final AtomicLong mqPublished = new AtomicLong();
    private final AtomicLong mqFallback = new AtomicLong();
    private final AtomicLong consumed = new AtomicLong();
    private volatile boolean running = true;

    @Autowired
    public SpanPipeline(SpanRepository repo, SlidingWindowStats windowStats, MqSpanPublisher mqPublisher,
                        @Value("${trace.ingest.queue-capacity:20000}") int capacity,
                        @Value("${trace.ingest.threads:2}") int threads) {
        this(repo, windowStats, mqPublisher, capacity, threads, true);
    }

    public SpanPipeline(SpanRepository repo, int capacity, int threads, boolean autoStart) {
        this(repo, new SlidingWindowStats(), null, capacity, threads, autoStart);
    }

    public SpanPipeline(SpanRepository repo, SlidingWindowStats windowStats, MqSpanPublisher mqPublisher,
                        int capacity, int threads, boolean autoStart) {
        this.repo = repo;
        this.windowStats = windowStats;
        this.mqPublisher = mqPublisher;
        this.queue = new ArrayBlockingQueue<>(capacity);
        this.threads = threads;
        if (autoStart) start();
    }

    private void start() {
        consumers = Executors.newFixedThreadPool(threads, r -> {
            Thread t = new Thread(r, "span-consumer");
            t.setDaemon(true);
            return t;
        });
        for (int i = 0; i < threads; i++) consumers.submit(this::consumeLoop);
    }

    private void consumeLoop() {
        List<Span> batch = new ArrayList<>(500);
        while (running) {
            try {
                Span first = queue.poll(50, TimeUnit.MILLISECONDS);
                if (first == null) {
                    if (batch.isEmpty()) continue;
                } else {
                    batch.add(first);
                    queue.drainTo(batch, 499);
                }
                if (!batch.isEmpty()) {
                    handleBatch(batch);
                    batch.clear();
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                break;
            } catch (Exception e) {
                log.warn("[ingest] 批量落库失败（{} 条）: {}", batch.size(), e.getMessage());
                batch.clear();
            }
        }
    }

    /** MQ 消费端 / 本地队列共用：批量落库 + 滑动窗口统计 + 计数 */
    public void handleBatch(List<Span> batch) {
        if (batch == null || batch.isEmpty()) return;
        repo.insertBatch(batch);
        stored.addAndGet(batch.size());
        consumed.addAndGet(batch.size());
        batches.incrementAndGet();
        for (Span s : batch) windowStats.record(s.service(), s.durationMs());
    }

    public int ingest(List<Span> spans) {
        // 优先走 RabbitMQ 异步链路；发布失败 → 回退本地有界队列（不丢数据）
        if (mqPublisher != null && mqPublisher.enabled()) {
            try {
                int n = mqPublisher.publish(spans);
                if (n > 0) {
                    enqueued.addAndGet(n);
                    mqPublished.addAndGet(n);
                    return n;
                }
            } catch (Exception e) {
                mqFallback.incrementAndGet();
                log.warn("[ingest] MQ 发布失败，回退本地队列: {}", e.getMessage());
            }
        }
        int accepted = 0;
        for (Span s : spans) {
            if (queue.offer(s)) {
                enqueued.incrementAndGet();
                accepted++;
            } else {
                rejected.incrementAndGet();
                throw new QueueFullException("span 队列已满（舱壁隔离）: 已接受 " + accepted + " 条");
            }
        }
        return accepted;
    }

    public Map<String, Object> stats() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("queueDepth", queue.size());
        m.put("queueCapacity", queue.size() + queue.remainingCapacity());
        m.put("enqueued", enqueued.get());
        m.put("stored", stored.get());
        m.put("rejected", rejected.get());
        m.put("batches", batches.get());
        m.put("consumers", threads);
        m.put("mqEnabled", mqPublisher != null && mqPublisher.enabled());
        m.put("mqPublished", mqPublished.get());
        m.put("mqFallback", mqFallback.get());
        m.put("consumed", consumed.get());
        return m;
    }

    public boolean awaitStored(long expected, long timeoutMs) throws InterruptedException {
        long deadline = System.currentTimeMillis() + timeoutMs;
        while (System.currentTimeMillis() < deadline) {
            if (stored.get() >= expected) return true;
            Thread.sleep(30);
        }
        return stored.get() >= expected;
    }

    @PreDestroy
    public void shutdown() {
        running = false;
        if (consumers != null) consumers.shutdownNow();
    }
}
