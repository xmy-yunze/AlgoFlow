# 前端修复任务（审查 P1）

读 docs/reviews/frontend-codex.md 与 frontend-gemini.md，只修下面 P1，不扩大范围：
1. coachApi.js：15 秒超时覆盖完整响应体读取（json 读完才清计时器），读取期中止/网络错误统一中文提示。
2. CoachPage.vue：三接口同批请求失败时取消其余在途请求，杜绝重试重叠；离开页面卸载时中止在途请求。
3. 推荐题一键进入题目详情：CoachPage 触发事件，App.vue 接入现有题目详情流程，返回回到教练页；不动其他来源逻辑。
4. 返回按钮样式：style.css 新增 .coach-back 并在 CoachPage 使用，不再复用 App.vue scoped 的 .library-return。
5. 顺手 P2 两条：errorTypes 过滤空白串；VITE_COACH_API_BASE 末尾带 /api 时不重复拼接。
红线：不改 localStorage/备份格式/backend/现有逻辑，不加依赖。跑 npm test 与 npm run build 并如实记录。完成写 docs/dev/frontend-fix-done.md。
