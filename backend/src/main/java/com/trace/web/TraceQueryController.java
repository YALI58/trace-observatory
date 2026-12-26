package com.trace.web;

import com.trace.ingest.SpanPipeline;
import com.trace.sim.Span;
import com.trace.store.SpanRepository;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api")
public class TraceQueryController {

    private final SpanRepository repo;
    private final SpanPipeline pipeline;

    public TraceQueryController(SpanRepository repo, SpanPipeline pipeline) {
        this.repo = repo;
        this.pipeline = pipeline;
    }

    @GetMapping("/traces")
    public List<Map<String, Object>> recent(@RequestParam(value = "limit", defaultValue = "20") int limit) {
        List<Map<String, Object>> out = new ArrayList<>();
        for (String id : repo.recentTraceIds(Math.min(Math.max(limit, 1), 200))) {
            List<Span> spans = repo.findByTrace(id);
            if (spans.isEmpty()) continue;
            long start = spans.stream().mapToLong(Span::startTs).min().orElse(0);
            long end = spans.stream().mapToLong(s -> s.startTs() + s.durationMs()).max().orElse(0);
            Span slowest = spans.stream().max(Comparator.comparingInt(Span::durationMs)).orElse(spans.get(0));
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("traceId", id);
            m.put("startTs", start);
            m.put("totalMs", end - start);
            m.put("spanCount", spans.size());
            m.put("slowestService", slowest.service());
            m.put("slowestOperation", slowest.operation());
            m.put("slowestMs", slowest.durationMs());
            out.add(m);
        }
        return out;
    }

    @GetMapping("/traces/{traceId}")
    public ResponseEntity<Map<String, Object>> detail(@PathVariable("traceId") String traceId) {
        List<Span> spans = repo.findByTrace(traceId);
        if (spans.isEmpty()) return ResponseEntity.notFound().build();
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("traceId", traceId);
        out.put("spans", spans);
        Long start = spans.stream().mapToLong(Span::startTs).min().orElse(0L);
        out.put("startTs", start);
        long end = spans.stream().mapToLong(s -> s.startTs() + s.durationMs()).max().orElse(0L);
        out.put("totalMs", end - start);
        return ResponseEntity.ok(out);
    }

    @GetMapping("/stats")
    public Map<String, Object> stats() {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("spanCount", repo.countAll());
        out.put("traceCount", repo.countTraces());
        out.put("ingest", pipeline.stats());
        return out;
    }
}
