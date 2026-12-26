package com.trace.web;

import com.trace.ingest.SpanPipeline;
import com.trace.sim.Span;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api")
public class IngestController {

    private final SpanPipeline pipeline;

    public IngestController(SpanPipeline pipeline) {
        this.pipeline = pipeline;
    }

    @PostMapping("/spans")
    public Map<String, Object> ingest(@RequestBody List<Span> spans) {
        int accepted = pipeline.ingest(spans);
        return Map.of("accepted", accepted, "queueDepth", pipeline.stats().get("queueDepth"));
    }

    @GetMapping("/ingest/stats")
    public Map<String, Object> stats() {
        return pipeline.stats();
    }

    @ExceptionHandler(SpanPipeline.QueueFullException.class)
    public ResponseEntity<Map<String, String>> queueFull(SpanPipeline.QueueFullException e) {
        return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS).body(Map.of("error", e.getMessage()));
    }
}
