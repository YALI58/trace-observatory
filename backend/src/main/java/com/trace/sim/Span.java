package com.trace.sim;

public record Span(String traceId, String spanId, String parentSpanId, String service,
                   String operation, long startTs, int durationMs, String status) {
}
