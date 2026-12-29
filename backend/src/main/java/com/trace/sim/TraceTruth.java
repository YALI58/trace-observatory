package com.trace.sim;

/** 评测真值：trace 总时长、是否慢 trace、慢因（slowService/slowOperation）、关键路径（最大 self-time span） */
public record TraceTruth(String traceId, long traceTotalMs, boolean slow, String slowService,
                         String slowOperation, int slowDurationMs,
                         String criticalService, String criticalOperation, int criticalSelfMs,
                         String pattern, String source) {
}
