package com.trace.web;

import com.trace.agg.CriticalPathAnalyzer;
import com.trace.sim.Span;
import com.trace.sim.TraceTruth;
import com.trace.sim.TruthStore;
import com.trace.store.SpanRepository;
import org.springframework.web.bind.annotation.*;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** 关键路径 vs 模拟器真值逐条对比 */
@RestController
@RequestMapping("/api/eval")
public class EvalController {

    private final TruthStore truthStore;
    private final SpanRepository repo;

    public EvalController(TruthStore truthStore, SpanRepository repo) {
        this.truthStore = truthStore;
        this.repo = repo;
    }

    @GetMapping("/critical-path")
    public Map<String, Object> criticalPathEval() {
        List<TraceTruth> truths = truthStore.all();
        int hit = 0, slowTotal = 0, slowHit = 0;
        for (TraceTruth t : truths) {
            List<Span> spans = repo.findByTrace(t.traceId());
            if (spans.isEmpty()) continue;
            CriticalPathAnalyzer.CriticalPath cp = CriticalPathAnalyzer.analyze(spans);
            boolean ok = cp != null && cp.criticalService().equals(t.criticalService())
                    && cp.criticalOperation().equals(t.criticalOperation())
                    && cp.criticalSelfMs() == t.criticalSelfMs();
            if (ok) hit++;
            if (t.slow()) {
                slowTotal++;
                if (ok && cp.criticalService().equals(t.slowService()) && cp.criticalOperation().equals(t.slowOperation())) slowHit++;
            }
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("traces", truths.size());
        out.put("hit", hit);
        out.put("hitRate", truths.isEmpty() ? 0 : Math.round(hit * 1000.0 / truths.size()) / 10.0);
        out.put("slowTraces", slowTotal);
        out.put("slowHit", slowHit);
        return out;
    }
}
