import type { CriticalPath, Span, Summary, TraceDetail } from '../api'

interface Props {
  detail: TraceDetail | null
  cp: CriticalPath | null
  summary: Summary | null
  summarizing: boolean
  onSummarize: () => void
  highlightSpanId: string | null
  onSelectSpan: (span: Span) => void
}

export default function SpanDrawer({ detail, cp, summary, summarizing, onSummarize, highlightSpanId, onSelectSpan }: Props) {
  if (!detail || !cp) {
    return (
      <section data-testid="span-drawer" className="h-[36vh] md:h-[38vh] shrink-0 border-t border-line bg-panel p-4 overflow-y-auto">
        <p className="text-xs text-muted font-mono">选择左侧一条 trace → 这里展开关键路径与 span 明细。</p>
      </section>
    )
  }
  const selfById = new Map(cp.spans.map((s) => [s.spanId, s.selfMs]))
  const total = Math.max(1, detail.totalMs)
  const pct = Math.round((cp.criticalSelfMs / total) * 100)

  return (
    <section data-testid="span-drawer" className="h-[36vh] md:h-[38vh] shrink-0 border-t border-line bg-panel px-4 py-3 overflow-y-auto">
      <div className="flex flex-wrap items-center gap-x-4 gap-y-1 mb-2">
        <span className="font-mono text-[11px] tracking-widest text-neon">CRITICAL PATH</span>
        <span className="font-mono text-[11px] text-muted">trace #{detail.traceId.slice(-8)} · {detail.totalMs}ms · {detail.spans.length} spans</span>
        <span data-testid="critical-path-bar" className="font-mono text-[11px] text-alarm">
          → {cp.criticalService} · {cp.criticalOperation}（self {cp.criticalSelfMs}ms · {pct}%）
        </span>
        <button data-testid="btn-summary" onClick={onSummarize} disabled={summarizing}
          className="ml-auto px-2 py-1 text-[11px] font-mono border border-neon text-neon hover:bg-neon hover:text-ink disabled:opacity-40 rounded whitespace-nowrap">
          {summarizing ? 'AI 摘要中…' : 'AI 慢因摘要'}
        </button>
      </div>

      {summary && (
        <div data-testid="summary-line" className={`text-xs mb-2 font-mono ${summary.degraded ? 'text-amber-400' : 'text-neon'}`}>
          {summary.degraded ? '启发式：' : 'AI：'}{summary.summary}
          {summary.degraded && summary.degradeReason ? `（${summary.degradeReason}）` : ''}
        </div>
      )}

      <table className="w-full text-[11px] font-mono border-collapse" data-testid="span-table">
        <thead>
          <tr className="text-muted text-left">
            <th className="py-1 pr-2 font-normal">service</th>
            <th className="py-1 pr-2 font-normal">operation</th>
            <th className="py-1 pr-2 font-normal text-right">dur</th>
            <th className="py-1 pr-2 font-normal text-right">self</th>
            <th className="py-1 font-normal w-[40%]">光路占比</th>
          </tr>
        </thead>
        <tbody>
          {detail.spans.map((s) => {
            const self = selfById.get(s.spanId) ?? 0
            const isCrit = s.spanId === cp.criticalSpanId
            const isHigh = highlightSpanId === s.spanId
            const w = Math.max(2, Math.round((s.durationMs / total) * 100))
            return (
              <tr key={s.spanId} data-testid="span-row" data-span-id={s.spanId}
                onClick={() => onSelectSpan(s)}
                className={`cursor-pointer border-t border-line/60 ${isHigh ? 'bg-neon/10' : isCrit ? 'bg-alarm/10' : 'hover:bg-white/5'}`}>
                <td className={`py-1 pr-2 ${isCrit ? 'text-alarm' : 'text-fg'}`}>{s.service}</td>
                <td className="py-1 pr-2 text-fg/85">{s.operation}</td>
                <td className="py-1 pr-2 text-right">{s.durationMs}ms</td>
                <td className="py-1 pr-2 text-right">{self}ms</td>
                <td className="py-1">
                  <div className="h-1.5 bg-line/60 rounded-sm overflow-hidden">
                    <div className={`h-full ${isCrit ? 'bg-alarm' : 'bg-neon/70'}`} style={{ width: `${Math.min(100, w)}%` }} />
                  </div>
                </td>
              </tr>
            )
          })}
        </tbody>
      </table>
    </section>
  )
}
