# BLUEPRINT — trace-observatory（实时调用链观测台）

> Approved 2026-12-26 · 文件 #0 · 参照 PRODUCTION.md 12 关

## 1. 成功判据（可测）
- SC1 批量摄取 ≥1000 span/s（模拟压测），服务级 p50/p95/p99 与依赖图与模拟器真值一致
- SC2 注入慢 span 的 trace，关键路径 100% 标出耗时占比最大的 span 段（与真值对比）
- SC3 3D 星图 ≤5 服务 trace 光路实时可见，慢段高亮红脉冲
- SC4 AI 慢因摘要 ≥60% 命中注入慢因（无 key 降级不崩）
- SC5 `mvn test` 出评测数字；`npm run build` 过

## 2. 原则
- 数据引擎先行（摄取→存储→聚合→查询）
- 真值可验证：模拟器给 span 注入已知属性，评测直接对齐
- 3D 是主视图，表格放抽屉
- 热点聚合走内存滑动窗口

## 3. 流程全图
| Stage | Input | Output | Gate | Rollback |
|---|---|---|---|---|
| 生成 | seed+慢因注入 | span 批 | 确定性 | 可重放 |
| 摄取 | POST /api/spans | 入队 | 有界队列 | 满→429 舱壁 |
| 存储 | span | H2 行 | 批量写 | 写失败→内存留 |
| 聚合 | 窗口 | p50/p95/p99/错误率 | 5s 窗口 | 查询降级缓存 |
| 依赖图 | span parent/child | 服务边 | 无环 | — |
| 关键路径 | trace 树 | 最慢 span 链 | 自身耗时（排除子 span） | 无→空 |
| 摘要 | 关键路径 | 慢因摘要 | 无 key 降级 | — |
| 星图 | 聚合+光路 | 3D 光路 | 断连→STALE | 静态快照 |

## 4. 文件清单
```
backend/  pom.xml · TraceObservatoryApplication
  sim/TraceSimulator · SimConfig
  ingest/SpanIngestController · SpanPipeline
  store/SpanRepository(H2)
  agg/SlidingWindowStats · DependencyGraph · CriticalPath
  ai/SlowCauseSummarizer · HeuristicSummarizer
  eval/TraceEvalHarness
  web/TraceQueryController · StatsController
backend/src/test/  IngestAndAggTest · CriticalPathTest · EvalTest
frontend/  Vite+React+TS+Tailwind+three+r3f+postprocessing（scene/StarMapScene · drawer/SpanDrawer · list/TraceList）
docs/PRODUCTION.md · README.md · .gitignore · SIGNATURE.md
```

## 5. 批次
| 批 | 范围 | 可跑终点 |
|---|---|---|
| B1 | 模拟器+摄取+H2 存储 | `mvn test` 1000 span 入库可查 |
| B2 | 聚合+依赖图+关键路径+真值对比 | `mvn test` 关键路径 100% 命中、p95 误差<1ms |
| B3 | AI 摘要+降级+评测 | `mvn test` 命中率≥60% |
| B4 | 前端 3D 星图+抽屉+SSE | 3D 光路+慢段红脉冲+识图断言 |
| B5 | 压测+12 关验收+README+推送 | 全绿+公开 |

## 6. 验收
- B1：POST 1000 span → GET 可查；队列满 429
- B2：注入慢 span → 关键路径 100% 命中；p95 与真值误差<1ms
- B3：摘要命中率≥60%；NO key 不崩
- B4：星图渲染+慢段红脉冲+识图断言（DOM+几何+画布像素）
- B5：压测数字落盘+12 关 checklist 逐项

## 7. 范围锁
不做真实 OTel collector；不做多租户；不做长期归档；不做移动端；不做全量 span 搜索 UI（只 trace 级）

## 8. 决策点（已定）
D1 H2+内存窗口 ✔ · D2 模拟器 seed 可重放 ✔ · D3 关键路径=span 自身耗时最大链 ✔ · D4 React+Tailwind+three+r3f+postprocessing ✔ · D5 独立仓库 trace-observatory ✔

## PRODUCTION 12 关落点
1 立项 kill: 关键路径<100% 停｜1.5 意图层: 菜单已选｜2 数据: span 真值注入｜3 权限: 密钥只服务端/ID 不可枚举｜4 集成: 队列满 429+超时｜5 评测: 关键路径/p95 与真值一致｜6 安全: 输出 schema 校验+限流｜7 合规: 展示声明｜8 人工: 只读分析｜9 可观测: 摄取吞吐/p99 看板｜10 验收: 功能/性能/安全/成本/回滚｜11 运营: runbook｜12 纠错: 失败样本入回归
