import { useCallback, useEffect, useMemo, useState } from 'react'
import {
  api, type CriticalPath, type DepEdge, type Span, type Summary,
  type TraceDetail, type TraceSummary,
} from './api'
import TopBar from './components/TopBar'
import TraceList from './panel/TraceList'
import SpanDrawer from './panel/SpanDrawer'
import StarMapScene, { type PathInfo } from './scene/StarMapScene'

function computePath(detail: TraceDetail, cp: CriticalPath): PathInfo {
  const byId = new Map(detail.spans.map((s) => [s.spanId, s]))
  const chain: Span[] = []
  let cur: Span | undefined = byId.get(cp.criticalSpanId)
  while (cur) {
    chain.unshift(cur)
    cur = cur.parentSpanId ? byId.get(cur.parentSpanId) : undefined
  }
  const nodes: string[] = []
  for (const s of chain) {
    if (nodes[nodes.length - 1] !== s.service) nodes.push(s.service)
  }
  return { nodes, critical: cp.criticalService, criticalOperation: cp.criticalOperation }
}

export default function App() {
  const [traces, setTraces] = useState<TraceSummary[]>([])
  const [edges, setEdges] = useState<DepEdge[]>([])
  const [selectedId, setSelectedId] = useState<string | null>(null)
  const [detail, setDetail] = useState<TraceDetail | null>(null)
  const [cp, setCp] = useState<CriticalPath | null>(null)
  const [summary, setSummary] = useState<Summary | null>(null)
  const [summarizing, setSummarizing] = useState(false)
  const [highlightSpanId, setHighlightSpanId] = useState<string | null>(null)
  const [traceCount, setTraceCount] = useState(60)
  const [seed, setSeed] = useState(42)
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState<string | null>(null)

  const loadList = useCallback(async () => {
    try {
      const [list, graph] = await Promise.all([api.traces(30), api.depGraph()])
      setTraces(list)
      setEdges(graph.edges ?? [])
      setError(null)
      return list
    } catch (e) {
      setError(String(e))
      return []
    }
  }, [])

  useEffect(() => {
    loadList()
  }, [loadList])

  async function selectTrace(id: string) {
    setSelectedId(id)
    setSummary(null)
    setHighlightSpanId(null)
    try {
      const [d, c] = await Promise.all([api.trace(id), api.criticalPath(id)])
      setDetail(d)
      setCp(c)
    } catch (e) {
      setError(String(e))
    }
  }

  async function runSim() {
    setBusy(true)
    setError(null)
    try {
      await api.sim(traceCount, seed)
      const list = await loadList()
      if (list.length) await selectTrace(list[0].traceId)
    } catch (e) {
      setError(String(e))
    } finally {
      setBusy(false)
    }
  }

  async function summarize() {
    if (!selectedId) return
    setSummarizing(true)
    try {
      setSummary(await api.summary(selectedId))
    } catch (e) {
      setError(String(e))
    } finally {
      setSummarizing(false)
    }
  }

  function selectSpan(s: Span) {
    setHighlightSpanId(s.spanId)
  }

  const path = useMemo<PathInfo | null>(() => {
    if (!detail || !cp) return null
    return computePath(detail, cp)
  }, [detail, cp])

  const highlightService = useMemo(() => {
    if (!detail || !highlightSpanId) return null
    return detail.spans.find((s) => s.spanId === highlightSpanId)?.service ?? null
  }, [detail, highlightSpanId])

  return (
    <div className="h-full flex flex-col" data-selected-service={highlightService ?? ''}>
      <TopBar
        traceCount={traceCount}
        seed={seed}
        onCount={setTraceCount}
        onSeed={setSeed}
        onSim={runSim}
        onRefresh={loadList}
        busy={busy}
        info={`${traces.length} traces · ${edges.length} edges`}
      />
      {error && <div className="px-4 py-1 text-xs font-mono text-alarm border-b border-line">{error}</div>}
      <main className="relative flex-1 min-h-0">
        <StarMapScene edges={edges} path={path} highlightService={highlightService} />
        <TraceList traces={traces} selectedId={selectedId} onSelect={selectTrace} />
        <div className="absolute right-3 bottom-3 font-mono text-[10px] text-muted text-right pointer-events-none select-none">
          <div>节点 = 服务 · 绿光点 = 依赖流 · 选中 trace 亮起关键光路</div>
          <div>红段 = 最慢 span（关键路径）· 点 span 行高亮节点</div>
        </div>
      </main>
      <SpanDrawer
        detail={detail}
        cp={cp}
        summary={summary}
        summarizing={summarizing}
        onSummarize={summarize}
        highlightSpanId={highlightSpanId}
        onSelectSpan={selectSpan}
      />
    </div>
  )
}
