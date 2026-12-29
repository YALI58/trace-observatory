# SET UP — 从零到运行的完整步骤

> 目标：clone 后 5 分钟内看到 3D 星图 + 关键路径光路 + AI 慢因摘要。

## 前置条件

| 软件 | 版本 | 用途 | 检查命令 |
|---|---|---|---|
| JDK | 17+ | 编译与运行 | `java -version` |
| Maven | 3.9+ | 构建 | `mvn -version` |
| Node.js | 20+ | 前端构建 | `node -v` |
| RabbitMQ | 3.13+ | 异步摄取（可选，不装走本地队列） | `rabbitmqctl status` 或 `ss -tlnp | grep 5672` |
| NVIDIA API Key | — | LLM 慢因摘要（可选，不设走启发式降级） | [build.nvidia.com](https://build.nvidia.com) |

## 步骤 1：克隆仓库

```bash
git clone https://github.com/YALI58/trace-observatory.git
cd trace-observatory
```

## 步骤 2：配置环境变量

```bash
cp .env.example .env
# 编辑 .env，填入 NIM_API_KEY（可选）
# RabbitMQ 默认 guest/guest 连本机；如果自定义了凭证，填入 RABBITMQ_USER/PASSWORD
```

## 步骤 3：构建后端

```bash
cd backend
mvn -DskipTests package
# 产出: target/trace-observatory-0.1.0.jar
```

## 步骤 4：启动后端

```bash
export $(grep -v '^#' ../.env | xargs)
java -jar target/trace-observatory-0.1.0.jar
# 服务启动在 :9400
```

验证：
```bash
curl http://localhost:9400/api/stats | python3 -m json.tool
# 应返回 spanCount/traceCount/ingest 管线状态
```

## 步骤 5：生成 trace 数据

```bash
# 生成 60 条 trace（480 个 span）用于演示
curl -X POST localhost:9400/api/sim/generate \
  -H 'Content-Type: application/json' \
  -d '{"traces": 60, "seed": 42}'
# 返回 {traces: 60, spans: 480, slowTraces: 15, truth: [...]}
```

## 步骤 6：构建前端

```bash
cd ../frontend
npm install
npm run build
```

启动开发服务器（带 API 代理）：
```bash
npm run dev
# 服务启动在 :5174，/api 代理到 :9400
```

或用生产构建 + preview：
```bash
npm run preview
# 服务启动在 :4273
```

## 步骤 7：打开星图

浏览器打开 http://localhost:5174（或 :4273）

**你会看到：**
- 顶栏：trace 数量/seed 输入 + 「生成并载入」+ 「刷新」
- 左侧浮层：trace 列表（缩略光路 SVG：绿=正常、红=慢段）
- 中央：3D 星图（5 个服务星节点 + 依赖线 + 选中 trace 的关键路径光路）
- 底部抽屉：span 明细表（service / operation / duration / self / 占比条）+ AI 慢因按钮

**操作：**
1. 点列表里任一 trace
2. 3D 星图亮起关键路径光路（最慢 span 段红脉冲）
3. 底部抽屉展开 span 明细表（可点行高亮对应节点）
4. 点「AI 慢因摘要」→ 一句话根因

## 步骤 8：跑测试

```bash
# 后端测试（摄取/确定性/关键路径 100% 对真值/统计/摘要降级/MQ 路径）
cd backend && mvn test
# 期望: Tests run: N, Failures: 0

# RabbitMQ 路径需要本地 RabbitMQ 运行
RABBITMQ_USER=guest RABBITMQ_PASSWORD=guest mvn test

# 前端识图验收（DOM/几何/画布像素断言）
cd ../tests/e2e && npm i && npm run test:e2e
# 期望: 8 passed, 0 failed
```

## 故障排查

| 症状 | 原因 | 修法 |
|---|---|---|
| 端口 9400 被占 | 其他进程占用 | `lsof -i :9400` 找到并 kill |
| RabbitMQ auth 失败 | guest/guest 只允许 localhost | 用自定义账号或改 env |
| MQ 发布失败 | RabbitMQ 未启动 | `rabbitmq-server` 启动；或 `TRACE_MQ_ENABLED=false` 走本地队列 |
| LLM 摘要为空 | NIM 限流或超时 | Agent 自动降级启发式（degraded=true），功能不损失 |
| 前端 /api 请求 404 | 后端未启动或端口不对 | 确认 :9400 health OK |
