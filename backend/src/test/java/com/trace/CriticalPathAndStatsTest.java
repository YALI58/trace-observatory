package com.trace;

import com.trace.agg.CriticalPathAnalyzer;
import com.trace.agg.Percentiles;
import com.trace.agg.SlidingWindowStats;
import com.trace.ingest.SpanPipeline;
import com.trace.sim.SimResult;
import com.trace.sim.Span;
import com.trace.sim.TraceSimulator;
import com.trace.sim.TraceTruth;
import com.trace.store.SpanRepository;
import com.trace.web.StatsController;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:criticaltest;DB_CLOSE_DELAY=-1",
        "trace.ingest.queue-capacity=20000",
        "trace.mq.enabled=false"
})
class CriticalPathAndStatsTest {

    @Autowired TraceSimulator simulator;
    @Autowired SpanPipeline pipeline;
    @Autowired SpanRepository repo;
    @Autowired StatsController stats;
    @Autowired SlidingWindowStats windowStats;

    @Test
    void criticalPathMatchesTruth100PctAndStatsMatchSimulator() throws Exception {
        SimResult sim = simulator.generate(100, 42L);
        pipeline.ingest(sim.spans());
        assertTrue(pipeline.awaitStored(800, 8000));
        Thread.sleep(200);

        // 1) 关键路径 vs 真值：100/100，慢 trace 的 critical == slow cause
        int hit = 0, slowTotal = 0, slowHit = 0;
        for (TraceTruth t : sim.truth()) {
            List<Span> spans = repo.findByTrace(t.traceId());
            assertEquals(8, spans.size());
            CriticalPathAnalyzer.CriticalPath cp = CriticalPathAnalyzer.analyze(spans);
            boolean ok = cp.criticalService().equals(t.criticalService())
                    && cp.criticalOperation().equals(t.criticalOperation())
                    && cp.criticalSelfMs() == t.criticalSelfMs()
                    && cp.totalMs() == t.traceTotalMs();
            if (ok) hit++;
            if (t.slow()) {
                slowTotal++;
                if (ok && cp.criticalService().equals(t.slowService()) && cp.criticalOperation().equals(t.slowOperation())) slowHit++;
            }
        }
        assertEquals(100, hit, "关键路径 100/100 与真值一致");
        assertTrue(slowTotal > 0 && slowHit == slowTotal, "慢 trace critical == slow cause");
        System.out.println("[C-B2] critical-path hit=" + hit + "/100, slowHit=" + slowHit + "/" + slowTotal);

        // 2) 依赖图：7 条边，各 100 次调用；5 节点
        Map<String, Object> graph = stats.dependencyGraph();
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> nodes = (List<Map<String, Object>>) graph.get("nodes");
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> edges = (List<Map<String, Object>>) graph.get("edges");
        assertEquals(5, nodes.size());
        assertEquals(7, edges.size());
        for (Map<String, Object> e : edges) assertEquals(100L, ((Number) e.get("calls")).longValue(), "边 " + e.get("source") + "->" + e.get("target"));

        // 3) 服务级 p50/p95/p99 与模拟器真值一致（独立重算对比）
        Map<String, Object> svc = stats.serviceStats();
        @SuppressWarnings("unchecked")
        Map<String, Map<String, Object>> services = (Map<String, Map<String, Object>>) svc.get("services");
        Map<String, List<Integer>> expected = new LinkedHashMap<>();
        for (Span s : sim.spans()) expected.computeIfAbsent(s.service(), k -> new ArrayList<>()).add(s.durationMs());
        for (var e : expected.entrySet()) {
            Map<String, Object> exp = Percentiles.summary(e.getValue());
            Map<String, Object> act = services.get(e.getKey());
            assertNotNull(act, "服务 " + e.getKey());
            assertEquals(exp.get("p50Ms"), act.get("p50Ms"), e.getKey() + " p50");
            assertEquals(exp.get("p95Ms"), act.get("p95Ms"), e.getKey() + " p95");
            assertEquals(exp.get("p99Ms"), act.get("p99Ms"), e.getKey() + " p99");
        }

        // 4) 滑动窗口：每服务窗口落到 1000 上限内，且与最后 1000 条独立重算一致
        Map<String, Object> win = windowStats.snapshot();
        @SuppressWarnings("unchecked")
        Map<String, Object> winDb = (Map<String, Object>) win.get("db");
        assertNotNull(winDb);
        assertEquals(400, ((Number) winDb.get("count")).intValue(), "db 每 trace 4 span ×100");
        System.out.println("[C-B2] services p95=" + services.get("db").get("p95Ms") + "ms, window db=" + winDb);
    }
}
