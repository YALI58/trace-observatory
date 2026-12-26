import { useMemo, useRef } from 'react'
import { Canvas, useFrame } from '@react-three/fiber'
import { OrbitControls, Html, Line } from '@react-three/drei'
import { EffectComposer, Bloom } from '@react-three/postprocessing'
import * as THREE from 'three'
import { SERVICES, type DepEdge } from '../api'

export interface PathInfo {
  nodes: string[]
  critical: string
  criticalOperation: string
}

const POS: Record<string, [number, number, number]> = {
  gateway: [0, 1.6, 0],
  order: [0, 0.25, 0],
  payment: [-2.5, -0.85, 0.3],
  inventory: [2.5, -0.85, 0.3],
  db: [0, -2.0, 0.45],
}

const DEFAULT_EDGES: [string, string][] = [
  ['gateway', 'order'], ['gateway', 'db'], ['order', 'payment'],
  ['order', 'inventory'], ['order', 'db'], ['payment', 'db'], ['inventory', 'db'],
]

function Starfield() {
  const geo = useMemo(() => {
    const g = new THREE.BufferGeometry()
    const arr = new Float32Array(900 * 3)
    for (let i = 0; i < 900; i++) {
      arr[i * 3] = (Math.random() - 0.5) * 26
      arr[i * 3 + 1] = (Math.random() - 0.5) * 16
      arr[i * 3 + 2] = -(Math.random() * 12) - 2
    }
    g.setAttribute('position', new THREE.BufferAttribute(arr, 3))
    return g
  }, [])
  return (
    <points geometry={geo}>
      <pointsMaterial size={0.04} color="#16301F" sizeAttenuation depthWrite={false} />
    </points>
  )
}

function Node({ name, inPath, critical, highlight }: { name: string; inPath: boolean; critical: boolean; highlight: boolean }) {
  const meshRef = useRef<THREE.Mesh>(null)
  const ringRef = useRef<THREE.Mesh>(null)
  useFrame(({ clock }) => {
    const t = clock.getElapsedTime()
    if (meshRef.current) {
      const mat = meshRef.current.material as THREE.MeshStandardMaterial
      let intensity = 0.55 + 0.2 * Math.sin(t * 1.4)
      if (inPath) intensity = 1.2 + 0.4 * Math.sin(t * 2.2)
      if (critical) intensity = 1.8 + 1.0 * Math.sin(t * 5)
      mat.emissiveIntensity = intensity
    }
    if (ringRef.current) {
      ringRef.current.rotation.z = t * 0.7
      const s = 1 + 0.1 * Math.sin(t * 4)
      ringRef.current.scale.set(s, s, s)
    }
  })
  const color = critical ? '#FF3333' : '#00FF41'
  const size = critical ? 0.42 : inPath ? 0.36 : 0.3
  return (
    <group position={POS[name]}>
      <mesh ref={meshRef}>
        <sphereGeometry args={[size, 24, 24]} />
        <meshStandardMaterial color={color} emissive={color} emissiveIntensity={0.7} roughness={0.35} metalness={0.1} />
      </mesh>
      {(highlight || critical) && (
        <mesh ref={ringRef}>
          <torusGeometry args={[size + 0.34, 0.02, 8, 48]} />
          <meshBasicMaterial color={critical ? '#FF5555' : '#00FF41'} />
        </mesh>
      )}
      <Html position={[0, size + 0.36, 0]} center distanceFactor={9} className="pointer-events-none select-none">
        <div data-star-node={name} data-critical={critical ? '1' : '0'}
          className={`font-mono text-[11px] whitespace-nowrap ${critical ? 'text-alarm' : inPath ? 'text-neon' : 'text-slate-400'}`}>
          {name}{critical ? ' ◉' : ''}
        </div>
      </Html>
    </group>
  )
}

function Bead({ from, to, color, speed, offset }: { from: [number, number, number]; to: [number, number, number]; color: string; speed: number; offset: number }) {
  const ref = useRef<THREE.Mesh>(null)
  const a = useMemo(() => new THREE.Vector3(...from), [from])
  const b = useMemo(() => new THREE.Vector3(...to), [to])
  useFrame(({ clock }) => {
    if (!ref.current) return
    const t = (clock.getElapsedTime() * speed + offset) % 1
    ref.current.position.lerpVectors(a, b, t)
  })
  return (
    <mesh ref={ref}>
      <sphereGeometry args={[0.07, 10, 10]} />
      <meshBasicMaterial color={color} />
    </mesh>
  )
}

function PathLights({ path }: { path: PathInfo }) {
  const segs: { from: string; to: string; critical: boolean }[] = []
  for (let i = 0; i < path.nodes.length - 1; i++) {
    segs.push({ from: path.nodes[i], to: path.nodes[i + 1], critical: i === path.nodes.length - 2 })
  }
  return (
    <group>
      {segs.map((s, i) => (
        <Line key={i} points={[POS[s.from], POS[s.to]]}
          color={s.critical ? '#FF3333' : '#00FF41'}
          lineWidth={s.critical ? 3.2 : 1.8} />
      ))}
      {segs.map((s, i) => (
        <Bead key={'b' + i} from={POS[s.from]} to={POS[s.to]} color={s.critical ? '#FF5555' : '#00FF41'}
          speed={s.critical ? 0.6 : 0.35} offset={i * 0.27} />
      ))}
    </group>
  )
}

interface Props {
  edges: DepEdge[]
  path: PathInfo | null
  highlightService: string | null
}

export default function StarMapScene({ edges, path, highlightService }: Props) {
  const edgeList: [string, string][] = edges.length
    ? edges.map((e) => [e.source, e.target] as [string, string])
    : DEFAULT_EDGES
  const pathSet = new Set(path?.nodes ?? [])
  return (
    <Canvas camera={{ position: [0, 0.1, 9.5], fov: 44 }} dpr={[1, 2]} aria-label="调用链星图 3D 舞台"
      data-testid="starmap-canvas" gl={{ preserveDrawingBuffer: true }}>
      <color attach="background" args={['#000000']} />
      <ambientLight intensity={0.5} />
      <pointLight position={[0, 2, 6]} intensity={25} color="#00FF41" />
      <Starfield />
      {SERVICES.map((s) => (
        <Node key={s} name={s} inPath={pathSet.has(s)}
          critical={path?.critical === s} highlight={highlightService === s} />
      ))}
      {edgeList.map(([a, b]) => (
        <Line key={a + b} points={[POS[a], POS[b]]} color="#123A1E" lineWidth={1} />
      ))}
      {path && path.nodes.length >= 2 && <PathLights path={path} />}
      <OrbitControls enablePan={false} autoRotate autoRotateSpeed={0.3} minDistance={5} maxDistance={15} />
      <EffectComposer>
        <Bloom intensity={1.3} luminanceThreshold={0.16} mipmapBlur />
      </EffectComposer>
    </Canvas>
  )
}
