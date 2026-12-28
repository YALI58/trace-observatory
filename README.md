# trace-observatory — 实时调用链观测台

> 「慢请求告警响了，我点开 trace 只看到一串 span 表格，排 10 个服务谁是关键路径全靠肉眼——能不能直接告诉我时间花在哪？」

批量摄取 span → 实时聚合 p50/p95/p99 → 依赖图 → **关键路径（self-time 最大 span）** →
3D 星图把每条 trace 画成一条穿过服务星座的光路，最慢段红色脉冲；AI 慢因摘要一句话给结论。

## 架构

```
TraceSimulator(8 span/trace, seed 可重放, 每 4 条 1 条慢 trace, 慢因 5 种轮换)
   → POST /api/sim/generate 或 POST /api/spans（批量）
   → SpanPipeline: ArrayBlockingQueue(20000) + 2 消费者 + 批量 MERGE 落库（500/批 或 50ms）
       队列满 → 429 舱壁
   → H2 spans 表（trace_id 索引）
   → 聚合：Percentiles(p50/p95/p99) + SlidingWindowStats(最近1000/服务) + DependencyGraph
   → CriticalPathAnalyzer: self = 自身时长 − 子 span 之和，取最大者
   → SlowCauseSummarizer: LLM 慢因 JSON → 无 key/失败 → 启发式降级
   → 前端 3D 星图（React + Tailwind + Three r3f + Bloom）
```

## 实测数据（docs/eval-baseline.json）

| 指标 | 值 |
|---|---|
| 关键路径评测 | **200/200 命中（100%）**，50 条慢 trace → 50/50 命中 slow cause |
| 慢因摘要（LLM） | **10/10 命中**，0 降级，83.8s |
| 慢因摘要（无 key 启发式） | 10/10 命中 |
| 依赖图 | 5 节点 7 边，各 200 次调用 |
| 服务级 p95/p99 | 与模拟器独立重算完全一致（db p95=22ms p99=817ms） |
| 摄取吞吐 | **62,500 span/s**（16000 spans / 256ms，RabbitMQ 异步路径） |

## 快速开始

```bash
cd backend && mvn -DskipTests package && java -jar target/trace-observatory-0.1.0.jar   # :9400
cd frontend && npm i && npm run dev                                                     # :5174 (proxy /api)
# 可选 LLM 摘要
export NIM_API_KEY=...
```

```bash
curl -X POST localhost:9400/api/sim/generate -d '{"traces":60,"seed":42}'
curl localhost:9400/api/traces?limit=10
curl localhost:9400/api/traces/{id}/critical-path
curl localhost:9400/api/traces/{id}/summary
curl localhost:9400/api/dependency-graph
curl localhost:9400/api/stats/services
curl localhost:9400/api/eval/critical-path    # 关键路径 vs 真值
curl localhost:9400/api/eval/summary          # 慢因摘要命中率
```

## 验收

```bash
cd backend && mvn test                     # 4 测试类：摄取/队列满 429/确定性/关键路径 100%/统计/窗口/摘要降级
bash scripts/loadtest.sh 2000              # 压测 → logs/loadtest.txt
cd tests/e2e && npm i && npm run test:e2e    # 前端星图识图验收 8/8
```

## 构建方式

单人 + AI 辅助约 2 天完成（git log 可查）；评测数字来自自建确定性场景集（模拟器 seed 注入真值），证明闭环可复现，不是通用能力声明。

## 验收清单（可复现）
逐项清单见 [docs/ACCEPTANCE.md](docs/ACCEPTANCE.md)。要点：密钥只服务端；有界队列 429 舱壁；输出/摘要 schema 校验；无 key/失败自动降级；`/api/eval/*` 可复现基线。

## 前端设计

Cyberpunk UI（neon）· bg `#000000` / card `#0C130E` / neon `#00FF41` / alarm `#FF3333` ·
JetBrains Mono + Noto Sans SC · 全屏 3D 星图 + 左侧 trace 列表 + 底部 38vh 抽屉 ·
**Signature：关键路径即光路**——3D 光路红段 + trace 列表缩略光路 + 抽屉关键路径条（≥3 落点）
