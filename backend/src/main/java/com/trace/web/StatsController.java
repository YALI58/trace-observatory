package com.trace.web;

import com.trace.agg.CriticalPathAnalyzer;
import com.trace.agg.DependencyGraph;
import com.trace.agg.Percentiles;
import com.trace.agg.SlidingWindowStats;
import com.trace.sim.Span;
import com.trace.store.SpanRepository;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api")
public class StatsController {

    private final SpanRepository repo;
    private final SlidingWindowStats windowStats;

    public StatsController(SpanRepository repo, SlidingWindowStats windowStats) {
        this.repo = repo;
        this.windowStats = windowStats;
    }

    @GetMapping("/stats/services")
    public Map<String, Object> serviceStats() {
        List<Span> spans = repo.findAll();
        Map<String, List<Integer>> byService = new LinkedHashMap<>();
        List<Integer> all = new ArrayList<>();
        for (Span s : spans) {
            byService.computeIfAbsent(s.service(), k -> new ArrayList<>()).add(s.durationMs());
            all.add(s.durationMs());
        }
        Map<String, Object> services = new LinkedHashMap<>();
        for (Map.Entry<String, List<Integer>> e : byService.entrySet()) {
            services.put(e.getKey(), Percentiles.summary(e.getValue()));
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("services", services);
        out.put("total", Percentiles.summary(all));
        return out;
    }

    @GetMapping("/stats/window")
    public Map<String, Object> windowStats() {
        return windowStats.snapshot();
    }

    @GetMapping("/dependency-graph")
    public Map<String, Object> dependencyGraph() {
        return DependencyGraph.build(repo.findAll());
    }

    @GetMapping("/traces/{traceId}/critical-path")
    public ResponseEntity<CriticalPathAnalyzer.CriticalPath> criticalPath(@PathVariable("traceId") String traceId) {
        List<Span> spans = repo.findByTrace(traceId);
        if (spans.isEmpty()) return ResponseEntity.notFound().build();
        return ResponseEntity.ok(CriticalPathAnalyzer.analyze(spans));
    }
}
