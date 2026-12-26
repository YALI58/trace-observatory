package com.trace.ai;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.trace.agg.CriticalPathAnalyzer;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/** 慢因摘要：LLM 读关键路径 span 列表 → 一句结论；无 key / LLM 失败 / JSON 非法 → 启发式降级 */
@Slf4j
@Service
public class SlowCauseSummarizer {

    public record Summary(String traceId, String causeService, String causeOperation, String summary,
                          double confidence, boolean degraded, String degradeReason,
                          int criticalSelfMs, int totalMs, int criticalPct) {
    }

    private final LlmClient llm;
    private final ObjectMapper mapper = new ObjectMapper();

    public SlowCauseSummarizer(LlmClient llm) {
        this.llm = llm;
    }

    public Summary summarize(CriticalPathAnalyzer.CriticalPath cp) {
        int total = cp.totalMs() <= 0 ? 1 : (int) cp.totalMs();
        int self = cp.criticalSelfMs();
        int pct = (int) Math.round(100.0 * self / total);

        if (!llm.available()) {
            return heuristic(cp, pct, "no-api-key");
        }
        try {
            String system = """
                    你是分布式追踪分析专家。给定一条慢 trace 的 span 列表（含 selfMs=自身耗时，已排除子 span），
                    指出最可能造成慢的根因 span。只输出一个 JSON：
                    {"causeService":"服务名","causeOperation":"操作名","summary":"不超过40字的中文结论"}
                    必须从给定 span 的 service/operation 中原样选择，不要编造。""";
            StringBuilder user = new StringBuilder();
            user.append("traceId=").append(cp.traceId()).append(" totalMs=").append(cp.totalMs()).append('\n');
            for (CriticalPathAnalyzer.SelfSpan s : cp.spans()) {
                boolean crit = s.spanId().equals(cp.criticalSpanId());
                user.append(crit ? ">>> " : "    ").append(s.service()).append(" | ").append(s.operation())
                        .append(" | durationMs=").append(s.durationMs()).append(" | selfMs=").append(s.selfMs()).append('\n');
            }
            String raw = llm.chat(system, user.toString());
            JsonNode j = parse(raw);
            String svc = j.path("causeService").asText("");
            String op = j.path("causeOperation").asText("");
            String summary = j.path("summary").asText("");
            Set<String> valid = cp.spans().stream().map(CriticalPathAnalyzer.SelfSpan::service).collect(Collectors.toSet());
            boolean opValid = cp.spans().stream().anyMatch(s -> s.service().equals(svc) && s.operation().equals(op));
            if (svc.isBlank() || summary.isBlank() || !valid.contains(svc) || !opValid) {
                return heuristic(cp, pct, "llm-invalid-json");
            }
            double conf = pct >= 50 ? 0.88 : 0.65;
            return new Summary(cp.traceId(), svc, op, summary, conf, false, null, self, total, pct);
        } catch (Exception e) {
            return heuristic(cp, pct, "llm-failed: " + abbreviate(e.getMessage()));
        }
    }

    private Summary heuristic(CriticalPathAnalyzer.CriticalPath cp, int pct, String reason) {
        String summary = "耗时集中在 " + cp.criticalService() + " " + cp.criticalOperation()
                + "（self " + cp.criticalSelfMs() + "ms，占 trace 总时长 " + pct + "%）";
        double conf = pct >= 50 ? 0.8 : 0.6;
        return new Summary(cp.traceId(), cp.criticalService(), cp.criticalOperation(), summary, conf,
                true, reason, cp.criticalSelfMs(), (int) cp.totalMs(), pct);
    }

    private JsonNode parse(String raw) throws Exception {
        int s = raw.indexOf('{');
        int e = raw.lastIndexOf('}');
        if (s < 0 || e <= s) throw new IllegalStateException("无 JSON: " + abbreviate(raw));
        return mapper.readTree(raw.substring(s, e + 1));
    }

    private static String abbreviate(String s) {
        if (s == null) return "";
        return s.length() <= 80 ? s : s.substring(0, 80) + "...";
    }
}
