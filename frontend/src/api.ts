export interface Span { traceId: string; spanId: string; parentSpanId: string | null; service: string; operation: string; startTs: number; durationMs: number; status: string }
export interface TraceSummary { traceId: string; startTs: number; totalMs: number; spanCount: number; slowestService: string; slowestOperation: string; slowestMs: number }
export interface TraceDetail { traceId: string; startTs: number; totalMs: number; spans: Span[] }
export interface SelfSpan { spanId: string; service: string; operation: string; durationMs: number; selfMs: number }
export interface CriticalPath { traceId: string; totalMs: number; criticalSpanId: string; criticalService: string; criticalOperation: string; criticalSelfMs: number; spans: SelfSpan[] }
export interface Summary { traceId: string; causeService: string; causeOperation: string; summary: string; confidence: number; degraded: boolean; degradeReason: string | null; criticalSelfMs: number; totalMs: number; criticalPct: number }
export interface DepEdge { source: string; target: string; calls: number; avgMs: number }
export interface DepGraph { nodes: { service: string; spans: number; p99Ms: number }[]; edges: DepEdge[] }
export interface SimResult { traces: number; spans: number; accepted: number; slowTraces: number }

async function getJSON<T>(url: string): Promise<T> {
  const r = await fetch(url)
  if (!r.ok) throw new Error(url + ' -> ' + r.status)
  return r.json()
}
async function postJSON<T>(url: string, body?: unknown): Promise<T> {
  const r = await fetch(url, { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: body === undefined ? undefined : JSON.stringify(body) })
  if (!r.ok) throw new Error(url + ' -> ' + r.status)
  return r.json()
}
export const api = {
  traces: (limit = 30) => getJSON<TraceSummary[]>(`/api/traces?limit=${limit}`),
  trace: (id: string) => getJSON<TraceDetail>(`/api/traces/${id}`),
  criticalPath: (id: string) => getJSON<CriticalPath>(`/api/traces/${id}/critical-path`),
  summary: (id: string) => getJSON<Summary>(`/api/traces/${id}/summary`),
  depGraph: () => getJSON<DepGraph>('/api/dependency-graph'),
  sim: (traces: number, seed: number) => postJSON<SimResult>('/api/sim/generate', { traces, seed }),
}
export const SERVICES = ['gateway', 'order', 'payment', 'inventory', 'db'] as const
