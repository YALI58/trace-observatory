package com.trace;

import com.trace.ingest.SpanPipeline;
import com.trace.sim.SimResult;
import com.trace.sim.Span;
import com.trace.sim.TraceSimulator;
import com.trace.store.SpanRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:tracetest;DB_CLOSE_DELAY=-1",
        "trace.ingest.queue-capacity=20000",
        "trace.mq.enabled=false"
})
class IngestAndQueryTest {

    @Autowired TraceSimulator simulator;
    @Autowired SpanPipeline pipeline;
    @Autowired SpanRepository repo;

    @Test
    void generateIngestAndQuery() throws Exception {
        SimResult r = simulator.generate(50, 42L);
        assertEquals(50, r.traces());
        assertEquals(400, r.spanCount());
        assertEquals(400, r.spans().stream().map(Span::spanId).distinct().count(), "spanId 唯一");
        assertEquals(50, r.truth().size());
        long slowCount = r.truth().stream().filter(t -> t.slow()).count();
        assertEquals(13, slowCount, "50 条里每第 4 条慢 → 13 条");

        long baseline = repo.countAll();
        int accepted = pipeline.ingest(r.spans());
        assertEquals(400, accepted);
        assertTrue(pipeline.awaitStored(baseline + 400, 8000), "8000ms 内应全部落库");
        assertEquals(baseline + 400, repo.countAll());

        String tid = r.truth().get(0).traceId();
        List<Span> spans = repo.findByTrace(tid);
        assertEquals(8, spans.size());
        assertEquals("gateway", spans.get(0).service(), "按 start_ts 排序根部 gateway 在前");
        assertEquals("gateway", spans.get(0).operation().isEmpty() ? "x" : "gateway");

        List<String> recent = repo.recentTraceIds(5);
        assertEquals(5, recent.size());
        long ms = repo.countTraces();
        assertTrue(ms >= 50);
        System.out.println("[C-B1] 50 traces / 400 spans ingest+query OK, slow=" + slowCount + ", recent=" + recent.size());
    }

    @Test
    void queueFullRejectsWithBulkhead() {
        SpanPipeline small = new SpanPipeline(repo, 2, 1, false); // capacity=2, 不启动消费者
        List<Span> spans = simulator.generate(1, 1L).spans(); // 8 spans
        SpanPipeline.QueueFullException ex = assertThrows(SpanPipeline.QueueFullException.class,
                () -> small.ingest(spans));
        assertTrue(ex.getMessage().contains("已接受 2 条"));
        assertEquals(1, ((Number) small.stats().get("rejected")).intValue(), "队列满拒绝 1 条");
    }

    @Test
    void simulatorIsDeterministic() {
        assertEquals(simulator.generate(10, 7L), simulator.generate(10, 7L));
        assertNotEquals(simulator.generate(10, 7L).spans(), simulator.generate(10, 8L).spans());
    }
}
