package com.trace.web;

import com.trace.ingest.SpanPipeline;
import com.trace.sim.SimResult;
import com.trace.sim.TraceSimulator;
import com.trace.sim.TruthStore;
import org.springframework.web.bind.annotation.*;

import java.util.LinkedHashMap;
import java.util.Map;

@RestController
@RequestMapping("/api")
public class SimController {

    private final TraceSimulator simulator;
    private final SpanPipeline pipeline;
    private final TruthStore truthStore;

    public SimController(TraceSimulator simulator, SpanPipeline pipeline, TruthStore truthStore) {
        this.simulator = simulator;
        this.pipeline = pipeline;
        this.truthStore = truthStore;
    }

    public record SimRequest(Integer traces, Long seed) {}

    @PostMapping("/sim/generate")
    public Map<String, Object> generate(@RequestBody(required = false) SimRequest req) {
        int traces = req == null || req.traces() == null ? 200 : req.traces();
        if (traces <= 0 || traces > 5000) throw new IllegalArgumentException("traces 范围 1-5000");
        long seed = req == null || req.seed() == null ? 42L : req.seed();
        SimResult r = simulator.generate(traces, seed);
        truthStore.putAll(r.truth());
        int accepted = pipeline.ingest(r.spans());
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("traces", r.traces());
        out.put("spans", r.spanCount());
        out.put("accepted", accepted);
        out.put("slowTraces", r.truth().stream().filter(t -> t.slow()).count());
        out.put("truth", r.truth());
        return out;
    }
}
