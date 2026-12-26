package com.trace.sim;

import java.util.List;

public record SimResult(int traces, List<Span> spans, List<TraceTruth> truth) {

    public int spanCount() {
        return spans.size();
    }
}
