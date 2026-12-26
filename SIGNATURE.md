# SIGNATURE.md — what makes this repo not-a-template

**Persona:** 查慢请求的后端开发者
**Complaint (verbatim):** 「慢请求告警响了，我点开 trace 只看到一串 span 表格，排 10 个服务谁是关键路径全靠肉眼——能不能直接告诉我时间花在哪？」
**Design DNA:** Cyberpunk UI（neon）— bg `#000000` / card `#0C130E` / primary `#00FF41` / accent `#FF3333` / fg `#E0E0E0`；JetBrains Mono + Noto Sans SC；全屏 3D 星图 + 底部 40% 抽屉；密度 8；光流粒子/热力 green→amber→red
**Signature Move:** 关键路径即光路 — 每条 trace 一条光路穿过服务星图，最慢 span 段加粗红脉冲；点任一段→抽屉展开该 span
**Signature lands at:** `frontend/src/scene/StarMapScene.tsx`、`frontend/src/list/TraceList.tsx`（缩略光路）、`frontend/src/drawer/SpanDrawer.tsx`（头部关键路径条）
**Excluded defaults:** 表格当主界面、ECharts 默认蓝绿、2D 折线替代星图主视图、AI 聊天窗
