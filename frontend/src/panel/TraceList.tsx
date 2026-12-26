import type { TraceSummary } from '../api'

interface Props {
  traces: TraceSummary[]
  selectedId: string | null
  onSelect: (id: string) => void
}

function short(id: string) {
  return id.slice(-8)
}

export default function TraceList({ traces, selectedId, onSelect }: Props) {
  return (
    <aside data-testid="trace-list" className="absolute left-3 top-3 z-10 w-[260px] max-w-[70vw] max-h-[62vh] overflow-y-auto bg-black/80 border border-line rounded p-2 backdrop-blur-sm">
      <div className="font-mono text-[11px] tracking-widest text-neon mb-2 px-1">TRACES · 最近 {traces.length} 条</div>
      <ul className="space-y-1">
        {traces.map((t) => {
          const ratio = Math.min(1, Math.max(0.04, t.slowestMs / Math.max(t.totalMs, 1)))
          const selected = selectedId === t.traceId
          return (
            <li key={t.traceId}>
              <button data-testid="trace-item" data-trace={t.traceId} onClick={() => onSelect(t.traceId)}
                className={`w-full text-left px-2 py-1.5 rounded border font-mono text-[11px] transition-colors ${selected ? 'border-neon bg-neon/10' : 'border-transparent hover:border-line'}`}>
                <div className="flex items-center justify-between gap-2">
                  <span className="text-fg">#{short(t.traceId)}</span>
                  <span className="text-muted">{t.totalMs}ms</span>
                </div>
                <div className="flex items-center justify-between gap-2 mt-0.5">
                  <span className={ratio >= 0.5 ? 'text-alarm' : 'text-muted'}>{t.slowestService}·{t.slowestOperation}</span>
                  <span className="text-muted">{t.slowestMs}ms</span>
                </div>
                {/* 缩略光路：全长绿轨 + slowest 占比红段 */}
                <svg viewBox="0 0 100 4" preserveAspectRatio="none" className="w-full h-[5px] mt-1" aria-hidden>
                  <rect x="0" y="1" width="100" height="2" fill="#0B3A1C" />
                  <rect x="0" y="0.5" width={Math.round(ratio * 100)} height="3" fill={ratio >= 0.5 ? '#FF3333' : '#00FF41'} />
                </svg>
              </button>
            </li>
          )
        })}
      </ul>
    </aside>
  )
}
