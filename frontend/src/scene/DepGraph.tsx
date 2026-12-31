import { SERVICES, type DepEdge } from '../api'

export interface PathInfo {
  nodes: string[]
  critical: string
  criticalOperation: string
}

const POS: Record<string, [number, number]> = {
  gateway: [50, 14],
  order: [50, 38],
  payment: [24, 62],
  inventory: [76, 62],
  db: [50, 86],
}

const DEFAULT_EDGES: [string, string][] = [
  ['gateway', 'order'], ['gateway', 'db'], ['order', 'payment'],
  ['order', 'inventory'], ['order', 'db'], ['payment', 'db'], ['inventory', 'db'],
]

interface Props {
  edges: DepEdge[]
  path: PathInfo | null
  highlightService: string | null
}

export default function DepGraph({ edges, path, highlightService }: Props) {
  const edgeList: [string, string][] = edges.length
    ? edges.map((e) => [e.source, e.target] as [string, string])
    : DEFAULT_EDGES
  const pathSet = new Set(path?.nodes ?? [])
  const segs: { from: string; to: string; critical: boolean }[] = []
  if (path) {
    for (let i = 0; i < path.nodes.length - 1; i++) {
      segs.push({ from: path.nodes[i], to: path.nodes[i + 1], critical: i === path.nodes.length - 2 })
    }
  }
  return (
    <div className="absolute inset-0 bg-black" data-testid="dep-graph">
      <svg className="absolute inset-0 w-full h-full" viewBox="0 0 100 100" preserveAspectRatio="none" aria-hidden="true">
        {edgeList.map(([a, b]) => (
          <line
            key={`${a}-${b}`}
            x1={POS[a][0]} y1={POS[a][1]} x2={POS[b][0]} y2={POS[b][1]}
            stroke="#123A1E" strokeWidth={1} vectorEffect="non-scaling-stroke"
          />
        ))}
        {segs.map((s, i) => (
          <line
            key={`path-${i}`}
            data-path-seg={s.critical ? 'critical' : 'path'}
            x1={POS[s.from][0]} y1={POS[s.from][1]} x2={POS[s.to][0]} y2={POS[s.to][1]}
            stroke={s.critical ? '#FF3333' : '#00FF41'}
            strokeOpacity={0.9}
            strokeWidth={s.critical ? 3 : 2}
            vectorEffect="non-scaling-stroke"
          />
        ))}
      </svg>
      {SERVICES.map((name) => {
        const inPath = pathSet.has(name)
        const critical = path?.critical === name
        const highlight = highlightService === name
        return (
          <div
            key={name}
            data-star-node={name}
            data-critical={critical ? '1' : '0'}
            style={{ left: `${POS[name][0]}%`, top: `${POS[name][1]}%` }}
            className={`absolute -translate-x-1/2 -translate-y-1/2 px-2.5 py-1.5 border bg-black/85 font-mono text-[11px] whitespace-nowrap select-none transition-colors ${
              critical
                ? 'border-alarm text-alarm'
                : highlight
                  ? 'border-neon text-neon'
                  : inPath
                    ? 'border-neon/50 text-neon'
                    : 'border-line text-slate-400'
            }`}
          >
            {name}{critical ? ' ◉' : ''}
          </div>
        )
      })}
    </div>
  )
}
