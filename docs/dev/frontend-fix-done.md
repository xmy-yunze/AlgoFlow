# 前端修复完成记录（审查 P1）

依据 docs/dev-frontend-fix-task.md，只修清单内问题。

## 修改
1. **src/lib/coachApi.js**：15 秒计时器在 `res.json()` 读完后才在 `finally` 中清除，超时覆盖完整响应体读取；连接期/读取期的中止或网络错误统一转为中文提示（超时 / 无法连接）。`request` 新增可选外部 `signal`，四个接口函数末尾加可选 `signal` 参数（现有调用不受影响）。
2. **src/pages/CoachPage.vue**：同批三请求共用一个 AbortController，任一失败立即 abort 其余；用 `allSettled` 等全部结束才解除 loading，重试不会重叠；优先展示真实错误而非“已取消”。`onBeforeUnmount` 中止在途请求，卸载后不再写状态。
3. **推荐题进入详情**：推荐题卡片新增“进入题目”按钮，emit `open-problem`；App.vue 新增 `openCoachProblem`，以 `source: 'coach'` 接入现有详情流程（推荐理由取教练 reason），`closeDetail` 对 coach 来源返回 `#/profile/coach`，返回按钮/来源标签显示“AI 教练”。其他来源逻辑未改。
4. **返回按钮样式**：style.css 新增全局 `.coach-back`（及 `.coach-open`），CoachPage 改用 `.coach-back`，不再依赖 App.vue scoped 的 `.library-return`。
5. **P2**：`errorTypes` 过滤非字符串与空白串；`VITE_COACH_API_BASE` 末尾的 `/api`（含尾斜杠）会被去除，避免 `/api/api`。

## 红线
未改 localStorage / 备份格式 / backend，未加依赖。

## 验证
- `npm test`：36 通过，0 失败。
- `npm run build`：成功（仅有既存的 chunk > 500 kB 警告）。
- 说明：返回教练页后页面重新挂载，此前生成的结果不保留（未新增持久化，以免超出范围）。
