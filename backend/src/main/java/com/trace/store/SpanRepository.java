package com.trace.store;

import com.trace.sim.Span;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public class SpanRepository {

    private final JdbcTemplate jdbc;

    public SpanRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
        jdbc.execute("""
                CREATE TABLE IF NOT EXISTS spans (
                  trace_id VARCHAR(32) NOT NULL,
                  span_id VARCHAR(48) PRIMARY KEY,
                  parent_span_id VARCHAR(48),
                  service VARCHAR(32),
                  operation VARCHAR(96),
                  start_ts BIGINT,
                  duration_ms INT,
                  status VARCHAR(8)
                )""");
        jdbc.execute("CREATE INDEX IF NOT EXISTS idx_spans_trace ON spans(trace_id)");
    }

    public void insertBatch(List<Span> spans) {
        jdbc.batchUpdate("MERGE INTO spans (trace_id, span_id, parent_span_id, service, operation, start_ts, duration_ms, status) KEY(span_id) VALUES (?,?,?,?,?,?,?,?)",
                spans.stream().map(s -> new Object[]{s.traceId(), s.spanId(), s.parentSpanId(), s.service(),
                        s.operation(), s.startTs(), s.durationMs(), s.status()}).toList());
    }

    public long countAll() {
        Long c = jdbc.queryForObject("SELECT COUNT(*) FROM spans", Long.class);
        return c == null ? 0 : c;
    }

    public long countTraces() {
        Long c = jdbc.queryForObject("SELECT COUNT(DISTINCT trace_id) FROM spans", Long.class);
        return c == null ? 0 : c;
    }

    public List<Span> findAll() {
        return jdbc.query("SELECT trace_id, span_id, parent_span_id, service, operation, start_ts, duration_ms, status FROM spans ORDER BY trace_id, start_ts",
                (rs, i) -> new Span(rs.getString("trace_id"), rs.getString("span_id"), rs.getString("parent_span_id"),
                        rs.getString("service"), rs.getString("operation"), rs.getLong("start_ts"),
                        rs.getInt("duration_ms"), rs.getString("status")));
    }

    public List<Span> findByTrace(String traceId) {
        return jdbc.query("SELECT trace_id, span_id, parent_span_id, service, operation, start_ts, duration_ms, status FROM spans WHERE trace_id = ? ORDER BY start_ts ASC, duration_ms DESC",
                (rs, i) -> new Span(rs.getString("trace_id"), rs.getString("span_id"), rs.getString("parent_span_id"),
                        rs.getString("service"), rs.getString("operation"), rs.getLong("start_ts"),
                        rs.getInt("duration_ms"), rs.getString("status")),
                traceId);
    }

    public List<String> recentTraceIds(int limit) {
        return jdbc.query("SELECT trace_id FROM spans GROUP BY trace_id ORDER BY MIN(start_ts) DESC LIMIT ?",
                (rs, i) -> rs.getString("trace_id"), limit);
    }
}
