package com.trace.agg;

import com.trace.sim.Span;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** 关键路径 = self-time 最大的 span；self = 自身时长 − 直接子 span 时长之和（并列按输入顺序取先） */
public final class CriticalPathAnalyzer {

    private CriticalPathAnalyzer() {}

    public record SelfSpan(String spanId, String service, String operation, int durationMs, int selfMs) {
    }

    public record CriticalPath(String traceId, long totalMs, String criticalSpanId, String criticalService,
                               String criticalOperation, int criticalSelfMs, List<SelfSpan> spans) {
    }

    public static CriticalPath analyze(List<Span> spans) {
        if (spans.isEmpty()) return null;
        Map<String, Integer> childSum = new LinkedHashMap<>();
        for (Span s : spans) {
            if (s.parentSpanId() != null) {
                childSum.merge(s.parentSpanId(), s.durationMs(), Integer::sum);
            }
        }
        List<SelfSpan> selfs = new ArrayList<>();
        SelfSpan best = null;
        for (Span s : spans) {
            int self = Math.max(0, s.durationMs() - childSum.getOrDefault(s.spanId(), 0));
            SelfSpan ss = new SelfSpan(s.spanId(), s.service(), s.operation(), s.durationMs(), self);
            selfs.add(ss);
            if (best == null || ss.selfMs() > best.selfMs()) best = ss;
        }
        long start = spans.stream().mapToLong(Span::startTs).min().orElse(0);
        long end = spans.stream().mapToLong(s -> s.startTs() + s.durationMs()).max().orElse(0);
        return new CriticalPath(spans.get(0).traceId(), end - start, best.spanId(), best.service(),
                best.operation(), best.selfMs(), selfs);
    }
}
