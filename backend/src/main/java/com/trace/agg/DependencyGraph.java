package com.trace.agg;

import com.trace.sim.Span;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** 从 span 的 parent→child 关系统计服务调用依赖图：边 calls/avgMs，节点 count/p99 */
public final class DependencyGraph {

    private DependencyGraph() {}

    public static Map<String, Object> build(List<Span> spans) {
        Map<String, Span> byId = new LinkedHashMap<>();
        for (Span s : spans) byId.put(s.spanId(), s);

        Map<String, long[]> edgeCallsAndMs = new LinkedHashMap<>(); // edgeKey -> {calls, totalMs}
        Map<String, List<Integer>> nodeDurations = new LinkedHashMap<>();
        for (Span s : spans) {
            nodeDurations.computeIfAbsent(s.service(), k -> new ArrayList<>()).add(s.durationMs());
            if (s.parentSpanId() != null) {
                Span parent = byId.get(s.parentSpanId());
                if (parent != null) {
                    String key = parent.service() + "->" + s.service();
                    long[] acc = edgeCallsAndMs.computeIfAbsent(key, k -> new long[2]);
                    acc[0]++;
                    acc[1] += s.durationMs();
                }
            }
        }
        List<Map<String, Object>> nodes = new ArrayList<>();
        for (Map.Entry<String, List<Integer>> e : nodeDurations.entrySet()) {
            List<Integer> sorted = new ArrayList<>(e.getValue());
            sorted.sort(Integer::compareTo);
            Map<String, Object> n = new LinkedHashMap<>();
            n.put("service", e.getKey());
            n.put("spans", sorted.size());
            n.put("p99Ms", Percentiles.percentile(sorted, 99));
            nodes.add(n);
        }
        List<Map<String, Object>> edges = new ArrayList<>();
        for (Map.Entry<String, long[]> e : edgeCallsAndMs.entrySet()) {
            String[] st = e.getKey().split("->");
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("source", st[0]);
            m.put("target", st[1]);
            m.put("calls", e.getValue()[0]);
            m.put("avgMs", Math.round((double) e.getValue()[1] / e.getValue()[0] * 10) / 10.0);
            edges.add(m);
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("nodes", nodes);
        out.put("edges", edges);
        return out;
    }
}
