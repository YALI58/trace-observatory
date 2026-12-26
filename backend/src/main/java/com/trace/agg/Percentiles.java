package com.trace.agg;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** 最近秩百分位：index = ceil(p/100 × n) − 1；count/avg/p50/p95/p99 */
public final class Percentiles {

    private Percentiles() {}

    public static int percentile(List<Integer> sorted, double p) {
        if (sorted.isEmpty()) return 0;
        int idx = (int) Math.ceil(p / 100.0 * sorted.size()) - 1;
        idx = Math.max(0, Math.min(sorted.size() - 1, idx));
        return sorted.get(idx);
    }

    public static Map<String, Object> summary(Collection<Integer> durations) {
        List<Integer> sorted = new ArrayList<>(durations);
        sorted.sort(Integer::compareTo);
        Map<String, Object> m = new LinkedHashMap<>();
        int n = sorted.size();
        m.put("count", n);
        double avg = sorted.stream().mapToInt(Integer::intValue).average().orElse(0);
        m.put("avgMs", Math.round(avg * 10) / 10.0);
        m.put("p50Ms", percentile(sorted, 50));
        m.put("p95Ms", percentile(sorted, 95));
        m.put("p99Ms", percentile(sorted, 99));
        return m;
    }
}
