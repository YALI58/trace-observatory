package com.trace.agg;

import org.springframework.stereotype.Component;

import java.util.ArrayDeque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** 每服务最近 1000 条跨度耗时的滑动窗口（消费线程写入，读取快照加锁拷贝） */
@Component
public class SlidingWindowStats {

    public static final int WINDOW = 1000;

    private final Map<String, ArrayDeque<Integer>> windows = new ConcurrentHashMap<>();

    public void record(String service, int durationMs) {
        ArrayDeque<Integer> q = windows.computeIfAbsent(service, k -> new ArrayDeque<>());
        synchronized (q) {
            q.addLast(durationMs);
            while (q.size() > WINDOW) q.removeFirst();
        }
    }

    public Map<String, Object> snapshot() {
        Map<String, Object> out = new LinkedHashMap<>();
        for (Map.Entry<String, ArrayDeque<Integer>> e : windows.entrySet()) {
            synchronized (e.getValue()) {
                out.put(e.getKey(), Percentiles.summary(List.copyOf(e.getValue())));
            }
        }
        return out;
    }

    public void clear() {
        windows.clear();
    }
}
