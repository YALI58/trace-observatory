package com.trace.mq;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.trace.ingest.SpanPipeline;
import com.trace.sim.Span;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.util.List;

/** RabbitMQ 消费者：收 JSON 批次 → 批量落库 + 滑动窗口统计（并发 2） */
@Slf4j
@Component
@ConditionalOnProperty(prefix = "trace.mq", name = "enabled", havingValue = "true", matchIfMissing = true)
public class SpanMqListener {

    private final SpanPipeline pipeline;
    private final ObjectMapper mapper = new ObjectMapper();

    public SpanMqListener(SpanPipeline pipeline) {
        this.pipeline = pipeline;
    }

    @RabbitListener(queues = TraceMqConfig.QUEUE, concurrency = "2")
    public void onMessage(String body) {
        try {
            List<Span> spans = mapper.readValue(body, new TypeReference<List<Span>>() {});
            pipeline.handleBatch(spans);
        } catch (Exception e) {
            log.warn("[mq] span 批次消费失败: {}", e.getMessage());
        }
    }
}
