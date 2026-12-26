# 前端开发任务：AI 教练页（mock 联调）

先读 docs/ai-coach-decision.md（已拍板规格）、docs/dev-report-backend.md（后端接口）、src/App.vue、src/pages/、src/lib/、src/style.css，理解现有页面切换、训练档案 state 与 localStorage 结构后再动手。

## 做什么
1. 新增 src/lib/coachApi.js：封装 POST /api/coach/analysis、/api/coach/recommend、/api/coach/review-plan 与 GET /api/health。base URL 读 import.meta.env.VITE_COACH_API_BASE，默认 http://localhost:8080。统一超时（15 秒）、错误抛出可读中文信息。
2. 新增 AI 教练页（放 src/pages/，命名跟随现有页面风格）：
   - 从现有 state 取 sessions 与 legacyCompletedIds 组装请求体，字段与后端契约一致（Session 12 字段）；笔记每条截断 200 字，并提供“不发送笔记”开关（开则 note 置空）。
   - 每天分钟数输入（默认 60），一键生成：并行或顺序调用三接口，防重复提交，loading 状态，失败显示错误与重试按钮。
   - 展示：薄弱专题 Top3（名称、reason、样本量、证据题）、错因模式（type、count、advice）、summary；推荐题 1-3 道（problemId、NEW/REDO 标记、reason，能从现有题库查到标题就显示标题）；7 天计划（每天任务、estimatedMinutes）。
   - mode 为 RULE_FALLBACK 时明确标注“规则版（mock，未接真模型）”，不要冒充 AI 分析。
   - 样本不足、空档案时有友好空状态，不报错不白屏。
3. src/App.vue 只做最小改动：加一个“AI 教练”导航入口并挂载新页面，不改现有页面逻辑、推荐/记录/统计逻辑。
4. 样式写进 src/style.css，跟随现有视觉风格，iPhone 优先、单列布局。

## 红线
- 不改 localStorage 结构与 schemaVersion:1 备份格式；不改 backend/ 任何文件；不接真模型、不写任何密钥。
- 不引入新依赖（只用 Vue 3 现有能力）。
- 完成后写 docs/dev/frontend-done.md：改了哪些文件、请求体如何组装、如何本地联调（后端 bootRun + npm run dev）、未验证项如实写。能跑 npm test / npm run build 就跑并记录结果，跑不了如实说明，不要声称通过。
