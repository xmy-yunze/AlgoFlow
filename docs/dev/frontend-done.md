# 前端完成报告：AI 教练页（mock 联调）

日期：2026-12-26

## 改动文件
- 新增 `src/lib/coachApi.js`：封装 `GET /api/health`、`POST /api/coach/analysis`、`/api/coach/recommend`、`/api/coach/review-plan`。base URL 取 `VITE_COACH_API_BASE`，默认 `http://localhost:8080`（自动拼接 `/api`）。15 秒超时（AbortController），网络失败/超时/非 2xx（带 ProblemDetail.detail）/坏 JSON 都抛出中文错误。
- 新增 `src/pages/CoachPage.vue`：AI 教练页。
- `src/App.vue`（最小改动）：引入 CoachPage；新增 `coachOpen` 及路由 `#/profile/coach`；“我的”页底部“查看训练档案”旁加“AI 教练”入口；教练页作为二级页（隐藏底栏，与“专题训练统计”一致）。未改动现有页面、推荐/记录/统计逻辑。
- `src/style.css`：追加 `.coach-*` 样式，浅色卡片风格，单列、iPhone 优先。
- 未改 localStorage 结构、schemaVersion:1 备份格式、backend/；无新依赖；无密钥。

## 请求体组装
`buildCoachPayload(state, sendNotes)`：
- `sessions`：对 `state.sessions` 逐条映射 12 字段 `id, problemId, recordedAt, verdict, source, assistanceLevel, selfRating, masteryPercent(缺省 null), durationSeconds(缺省 null), errorTypes(缺省 []), note, updatedAt(有才发)`。`note` 截断为 200 字；勾选“不发送笔记”时 note 置为空串。只生成副本，不改 state。
- `legacyCompletedIds`：`state.legacyCompletedIds ?? state.completedIds ?? []`。
- recommend 额外 `count: 3`；review-plan 额外 `days: 7, minutesPerDay`（输入默认 60，前端校验 1–480）。
- 三接口 `Promise.all` 并行；loading 时按钮禁用防重复提交；失败显示错误与“重试”按钮。

## 展示
薄弱专题 Top3（名称/reason/样本量/证据题，能查到标题则显示标题+题号）、错因模式（type/count/advice）、summary；推荐 1–3 题（标题、题号、NEW→新题/REDO→重做、reason）；7 天计划（每天任务、estimatedMinutes 及当天合计，空日显示“休息或自由练习”）。任一响应 `mode === RULE_FALLBACK` 时显示“规则版（mock，未接真模型）”标签。空档案显示友好提示，空数组均有占位文案。

## 本地联调
1. 后端：`cd backend && gradle bootRun`（或 `./gradlew bootRun`，后端报告称 Wrapper 尚未生成），默认 8080，CORS 由后端配置。
2. 前端：`npm run dev`，打开“我的 → AI 教练”。如后端地址不同，设置 `VITE_COACH_API_BASE=http://host:port npm run dev`。

## 验证结果
- `npm test`：36/36 通过（既有测试，未新增教练页测试）。
- `npm run build`：成功（仅有既有的 chunk > 500 kB 警告）。

## 未验证项
- 未启动后端实际联调（后端报告自述 Gradle 本机构建失败），响应渲染按 `Models.java` 契约编写，未抓包确认。
- 未在真机/浏览器中手动查看页面和 iPhone 布局；CORS 是否允许 Vite dev 端口未实测。
