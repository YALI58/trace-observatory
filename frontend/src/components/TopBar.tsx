interface Props {
  traceCount: number
  seed: number
  onCount: (n: number) => void
  onSeed: (n: number) => void
  onSim: () => void
  onRefresh: () => void
  busy: boolean
  info: string
}

export default function TopBar({ traceCount, seed, onCount, onSeed, onSim, onRefresh, busy, info }: Props) {
  return (
    <header className="min-h-14 shrink-0 flex flex-wrap items-center gap-x-3 gap-y-1.5 px-3 py-2 md:h-14 md:flex-nowrap md:gap-4 md:px-4 md:py-0 border-b border-line bg-panel">
      <div className="hidden sm:block font-mono text-xs tracking-[0.25em] text-neon whitespace-nowrap">TRACE OBSERVATORY</div>
      <div className="flex items-center gap-2 min-w-0 w-full md:w-auto">
        <label className="font-mono text-[11px] text-muted whitespace-nowrap">traces</label>
        <input aria-label="trace 数量" type="number" min={1} max={2000} value={traceCount}
          onChange={(e) => onCount(Number(e.target.value) || 60)}
          className="w-16 bg-ink border border-line rounded px-2 py-1 text-xs font-mono" />
        <label className="font-mono text-[11px] text-muted whitespace-nowrap">seed</label>
        <input aria-label="随机种子" type="number" value={seed}
          onChange={(e) => onSeed(Number(e.target.value) || 42)}
          className="w-16 bg-ink border border-line rounded px-2 py-1 text-xs font-mono" />
        <button onClick={onSim} disabled={busy}
          className="px-3 py-1.5 text-xs font-mono border border-neon text-neon hover:bg-neon hover:text-ink disabled:opacity-40 rounded whitespace-nowrap">
          {busy ? '生成中…' : '生成并载入'}
        </button>
        <button onClick={onRefresh} className="px-2 py-1.5 text-xs font-mono border border-line text-muted hover:text-fg rounded whitespace-nowrap">刷新</button>
      </div>
      <div className="ml-auto font-mono text-[11px] text-muted whitespace-nowrap" data-testid="topbar-info">{info}</div>
    </header>
  )
}
