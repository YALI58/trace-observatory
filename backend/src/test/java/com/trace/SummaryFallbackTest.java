package com.trace;

import com.trace.ai.SlowCauseSummarizer;
import com.trace.agg.CriticalPathAnalyzer;
import com.trace.ingest.SpanPipeline;
import com.trace.sim.SimResult;
import com.trace.sim.Span;
import com.trace.sim.TraceSimulator;
import com.trace.sim.TraceTruth;
import com.trace.store.SpanRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:summarytest;DB_CLOSE_DELAY=-1",
        "trace.ingest.queue-capacity=20000",
        "trace.mq.enabled=false",
        "trace.llm.api-key="
})
class SummaryFallbackTest {

    @Autowired TraceSimulator simulator;
    @Autowired SpanPipeline pipeline;
    @Autowired SpanRepository repo;
    @Autowired SlowCauseSummarizer summarizer;

    @Test
    void heuristicSummaryHitsSlowCause100PctWithoutKey() throws Exception {
        SimResult sim = simulator.generate(40, 5L);
        pipeline.ingest(sim.spans());
        assertTrue(pipeline.awaitStored(320, 8000));
        Thread.sleep(100);

        int slowTotal = 0, hit = 0;
        for (TraceTruth t : sim.truth()) {
            if (!t.slow()) continue;
            slowTotal++;
            List<Span> spans = repo.findByTrace(t.traceId());
            CriticalPathAnalyzer.CriticalPath cp = CriticalPathAnalyzer.analyze(spans);
            SlowCauseSummarizer.Summary s = summarizer.summarize(cp);
            assertTrue(s.degraded(), "无 key 应降级");
            assertEquals("no-api-key", s.degradeReason());
            if (s.causeService().equals(t.slowService()) && s.causeOperation().equals(t.slowOperation())) hit++;
            assertTrue(s.summary().contains(s.causeService()), "摘要应包含慢因服务");
            assertTrue(s.criticalPct() > 0 && s.criticalPct() <= 100);
        }
        assertEquals(slowTotal, hit, "启发式慢因 100% 命中");
        System.out.println("[C-B3] heuristic summary slow=" + slowTotal + " hit=" + hit);
    }
}
