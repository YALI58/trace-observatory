package com.trace.sim;

import org.springframework.stereotype.Component;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class TruthStore {

    private final Map<String, TraceTruth> truths = new ConcurrentHashMap<>();

    public void putAll(Collection<TraceTruth> list) {
        for (TraceTruth t : list) truths.put(t.traceId(), t);
    }

    public TraceTruth get(String traceId) {
        return truths.get(traceId);
    }

    public List<TraceTruth> all() {
        return List.copyOf(truths.values());
    }

    public int size() {
        return truths.size();
    }
}
