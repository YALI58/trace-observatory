# 验收清单（可复现） — trace-observatory


> 构建方式：单人 + AI 辅助，约 2 天完成（见 git log）；下表每条都能用 `mvn test` / 脚本 / e2e 复现。
> 评测数字均来自本仓库自建的确定性场景集（真值由模拟器 seed 注入），证明的是闭环可复现，不是通用能力。
| 关 | 关卡 | 状态 | 证据 / 落点 |
|---|---|---|---|
| 1 | 立项与业务价值 | ✅ | persona：查慢请求的后端；kill：关键路径 <100% 停 |
| 1.5 | 意图层 | ✅ | 菜单已选（C 选题 / React+Tailwind+Three / 旗舰）；BLUEPRINT §8 |
| 2 | 数据就绪 | ✅ | 确定性 trace 模拟器（seed 重放，真值注入）；无 PII；H2 可删 |
| 3 | 权限与身份 | ✅ | NIM key 只服务端；traceId/spanId 非自增可枚举 |
| 4 | 集成与接口 | ✅ | RabbitMQ 异步链路 + 发布失败回退本地有界队列（队列满 429）；LLM 超时/失败 → 启发式降级 |
| 5 | 评测 | ✅ | 关键路径 200/200（100%）+ 摘要 10/10（LLM）10/10（启发式）；e2e 8/8 |
| 6 | 安全 | ✅ | 摘要 JSON schema 校验（cause 必须来自 span）；只读分析不执行 |
| 7 | 合规 | ✅ | 只读观测；LLM 摘要仅传关键路径 span 摘要，不含用户原文 |
| 8 | 人工控制 | ✅ | 只给摘要与可视化，不改系统 |
| 9 | 可观测性 | ✅ | /api/stats/services · /api/stats/window · /api/ingest/stats（enqueued/stored/rejected/batches） |
| 10 | 验收 | ✅ | mvn test 全绿 + loadtest 62,500 span/s + e2e 8/8 + 回滚（LLM 失败降级不崩） |
| 11 | 运营 | ✅ | 降级路径 runbook（无 key → 启发式）；压测脚本可复跑 |
| 12 | 纠错闭环 | ✅ | 真值对比失败样本即回归；基线 docs/eval-baseline.json 存档 |
