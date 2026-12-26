package com.trace.web;

import com.trace.agg.CriticalPathAnalyzer;
import com.trace.ai.SlowCauseSummarizer;
import com.trace.sim.Span;
import com.trace.sim.TruthStore;
import com.trace.sim.TraceTruth;
import com.trace.store.SpanRepository;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@RestController
@RequestMapping("/api")
public class SummaryController {

    private final SpanRepository repo;
    private final SlowCauseSummarizer summarizer;
    private final TruthStore truthStore;
    private final Map<String, SlowCauseSummarizer.Summary> cache = new ConcurrentHashMap<>();

    public SummaryController(SpanRepository repo, SlowCauseSummarizer summarizer, TruthStore truthStore) {
        this.repo = repo;
        this.summarizer = summarizer;
        this.truthStore = truthStore;
    }

    @GetMapping("/traces/{traceId}/summary")
    public ResponseEntity<SlowCauseSummarizer.Summary> summary(@PathVariable("traceId") String traceId,
                                                               @RequestParam(value = "refresh", defaultValue = "false") boolean refresh) {
        if (!refresh) {
            SlowCauseSummarizer.Summary cached = cache.get(traceId);
            if (cached != null) return ResponseEntity.ok(cached);
        }
        List<Span> spans = repo.findByTrace(traceId);
        if (spans.isEmpty()) return ResponseEntity.notFound().build();
        CriticalPathAnalyzer.CriticalPath cp = CriticalPathAnalyzer.analyze(spans);
        SlowCauseSummarizer.Summary s = summarizer.summarize(cp);
        cache.put(traceId, s);
        return ResponseEntity.ok(s);
    }

    @GetMapping("/eval/summary")
    public Map<String, Object> evalSummary(@RequestParam(value = "limit", defaultValue = "0") int limit) {
        List<TraceTruth> slows = truthStore.all().stream().filter(TraceTruth::slow).toList();
        if (limit > 0 && limit < slows.size()) slows = slows.subList(0, limit);
        int hit = 0, degraded = 0;
        for (TraceTruth t : slows) {
            List<Span> spans = repo.findByTrace(t.traceId());
            if (spans.isEmpty()) continue;
            SlowCauseSummarizer.Summary s = summarizer.summarize(CriticalPathAnalyzer.analyze(spans));
            cache.put(t.traceId(), s);
            if (s.degraded()) degraded++;
            if (s.causeService().equals(t.slowService()) && s.causeOperation().equals(t.slowOperation())) hit++;
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("slowTraces", slows.size());
        out.put("hit", hit);
        out.put("hitRate", slows.isEmpty() ? 0 : Math.round(hit * 1000.0 / slows.size()) / 10.0);
        out.put("degraded", degraded);
        return out;
    }
}
