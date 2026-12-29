# 代码审查报告：教练升为一级 Tab 与移动端布局修复

## 逐条审查结果

### 1. 功能逻辑是否零改动 — **部分**

- **已确认零改动**：
  - **数据结构与 localStorage 键**：沿用 `algoflow:v1:learning`、`algoflow:v1:training-choice`、`algoflow:celebration-day`，状态结构与会话字段未变（[recommendations.js](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/lib/recommendations.js#L4-L7)、[clearData.js](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/lib/clearData.js#L1)、[practice.js](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/lib/practice.js#L11-L18)）。
  - **备份格式**：导出保持 `schemaVersion: 1`，导入校验与按 ID 合并（冲突保留本地）逻辑未变（[App.vue](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/App.vue#L279-L290)、[backupImport.js](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/lib/backupImport.js#L19-L39)）。
  - **`coachApi` 接口与超时**：`/health`、`/coach/analysis`、`/coach/recommend`、`/coach/review-plan`、`/coach/chat`、`NOTE_LIMIT = 200`、60 秒超时及 `AbortController` 取消机制均未改（[coachApi.js](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/lib/coachApi.js#L1-L65)）。
  - **统计计算**：`learningStatistics`、`dailyActivity`、`trainingLog`、`dailySolvedCounts` / `heatLevel` 计算口径未改（[statistics.js](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/lib/statistics.js#L1-L12)、[dailyActivity.js](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/lib/dailyActivity.js#L4-L26)、[trainingLog.js](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/lib/trainingLog.js#L1-L9)、[trainingHeatmap.js](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/lib/trainingHeatmap.js#L4-L18)）。
  - **路由 hash 迁移**：`#/coach` 成为一级 Tab 路由，`#/profile/coach`（兼容尾斜杠和旧查询参数）通过 `history.replaceState` 无痕跳转 `#/coach`（[App.vue](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/App.vue#L366-L373)）。
- **发现的逻辑边界缺陷**：
  1. **教练总结建议页在记录训练后丢失生成结果**：从 `CoachPage`（总结建议）点击推荐题进入详情时，`openCoachProblem()` 传入 `{ summary: true }` 以保持 `<CoachPage v-if="summaryOpen">` 挂载（[App.vue](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/App.vue#L436-L442)、[App.vue](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/App.vue#L878-L882)）；但在详情页点击「记录本次训练 / 重新训练」时，`openRecording()` 与 `closeRecording()` 调用 `navigate(...)` 未透传 `summary`（[App.vue](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/App.vue#L443-L449)），导致 `summaryOpen` 变为 `false`、`CoachPage` 被卸载，用户返回「总结建议」后此前生成的三块建议丢失。
  2. **训练设置页误带今日题上下文**：`askCoach()` 判断当前题目时，刷题页排除了题库子页（`!browsingLibrary.value`），但今日页未排除训练设置子页（`!trainingSettingsOpen.value`）（[App.vue](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/App.vue#L296-L307)），导致在 `#/today/settings` 点击底栏「教练」或悬浮按钮时，上下文携带 `page: 'today/settings'` 却仍附带今日推荐题。

---

### 2. 是否越界改 `backend/`、`public/manifest`、图标、`AlgoFlow-爬虫/` — **部分**

- 已核对 [manifest.webmanifest](file:///Users/xiongmengyao/Desktop/AlgoFlow/public/manifest.webmanifest) 与 [index.html](file:///Users/xiongmengyao/Desktop/AlgoFlow/index.html)，内容保持原状，无本轮任务无关的修改；[coach-tab-done.md](file:///Users/xiongmengyao/Desktop/AlgoFlow/docs/dev/coach-tab-done.md#L10) 亦声明未触碰 `backend/`、manifest 和图标资源。
- **审查边界说明**：因本次要求严格只读且禁止运行命令，无法执行 `git status` / `git diff` 对 `backend/`、`public/icons/` 与 `AlgoFlow-爬虫/` 做目录级变更核验，需在验收阶段通过 `git status` 最终确认。

---

### 3. 是否新增依赖 — **通过**

- [package.json](file:///Users/xiongmengyao/Desktop/AlgoFlow/package.json#L12-L18) 与 [package-lock.json](file:///Users/xiongmengyao/Desktop/AlgoFlow/package-lock.json#L7-L15) 仅保留 `vue`、`@vitejs/plugin-vue`、`vite`，无任何新增运行时或开发依赖；`src/` 全部模块未引入外部新包。

---

### 4. 现有功能入口是否齐全无删减 — **通过**

- 底栏五 Tab（今日 / 刷题 / 教练 / 记录 / 我的）平级切换，教练居中闪电 logo，选中高亮；教练首页保留底栏，无返回按钮、无悬浮闪电按钮（[AppShell.vue](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/components/AppShell.vue#L5-L31)、[App.vue](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/App.vue#L630-L631)）。
- 今日页（日历、推荐题、问教练、已练/独立 AC 概览、训练设置）、刷题页（专题/子专题芯片、难度分段、随机抽题、重新抽题、专题题库与搜索筛选）、教练页（对话快捷提问、总结建议及返回对话、推荐题直达详情）、记录页（统计、四项筛选、去重档案、详情 CRUD）、我的页（身份卡、专题进度、全部专题统计、AI 教练入口跳 `#/coach`、训练设置、JSON 导出/预览合并导入/清空数据）全部齐全无删减。
- 轻微备注：在「记录本次训练」表单页（`recording === true`），因 `detail` 仍为真，悬浮闪电按钮依然显示（[App.vue](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/App.vue#L631)），建议表单态隐藏以减少误触。

---

### 5. 视觉是否达到任务要求 — **部分**

- **达标项**：
  - **风格组合**：Apple 健康分组白卡 + 毛玻璃底栏、多邻国紫渐变 Hero + 进度环 + 火焰打卡 + 立体按压主按钮、Keep 覆盖率环 + 占比条 + 热力日历、Notion 浅灰底（`#f2f2f7`）与克制字色层级均保持一致。
  - **本轮顺手修复项均落地**：题库筛选下拉框与弹层补边框且展开描边变紫（[style.css](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/style.css#L858-L863)）；「我的」页 4 个图标颜色类（默认紫/`green`/`orange`/`blue`）优先级与声明顺序正确生效（[App.vue](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/App.vue#L895-L936)、[style.css](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/style.css#L555-L566)）；窄屏今日卡采用 `grid-template-columns: auto minmax(0, 1fr)` 分隔进度环与文案（[style.css](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/style.css#L455-L459)）；数据管理卡与导入区统一 `12px` 间距（[style.css](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/style.css#L236-L237)）；日历弹窗在 341px 临界宽度下按 `100%` 计算左右留白并保留 7×44px（[style.css](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/style.css#L1281-L1284)）。
  - **字体层级 / 触控目标 / 状态 / 教练三卡**：34/22/17/15/13px 层级与 `tabular-nums` 清晰；全局按钮/链接/表单控件满足 `>= 44px` 触控目标；加载（骨架屏 + spinner）、错误（`role="alert"` + 重试）、空态、离线/规则版降级、禁用、焦点与 `prefers-reduced-motion` 状态齐全；[CoachPage.vue](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/pages/CoachPage.vue#L169-L265) 完整呈现三块卡片（1 薄弱专题分析、2 推荐题、3 7 天复习计划）及每块 `AI` / `规则版` `.mode-badge`。
- **存在的问题**：
  1. **今日页悬浮闪电按钮遮挡列表卡片**（见截图 [today.png](file:///Users/xiongmengyao/Desktop/AlgoFlow/docs/dev/ui2-shots/today.png)）：54×54 悬浮按钮压在「调整学习专题与难度」卡片右下角。原因是 [CoachButton.vue](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/components/CoachButton.vue#L13-L16) 避让选择器未包含 `.list-row` / `.training-settings-entry`。
  2. **底栏「教练」文字基线偏低且选中圆点贴底拥挤**（见截图 [coach.png](file:///Users/xiongmengyao/Desktop/AlgoFlow/docs/dev/ui2-shots/coach.png)、[today.png](file:///Users/xiongmengyao/Desktop/AlgoFlow/docs/dev/ui2-shots/today.png)）：`.tabbar .bolt` 尺寸为 `28px` 而其余 4 个图标为 `22px`，在 `justify-content: center` 下将「教练」标签往下推低，与左右 4 项文字基线不齐；同时选中指示点 `.tabbar [aria-current]:after` 位于 `bottom: 4px`（[style.css](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/style.css#L377-L396)），与「教练」文字间距过窄且几乎贴底边。
  3. **左右安全区局部遗漏**：`.chat` 左右内边距固定 `16px`，未适配 `env(safe-area-inset-left)` / `env(safe-area-inset-right)`（[style.css](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/style.css#L967)）；`.calendar-trigger` 固定 `right: 20px`，未适配 `env(safe-area-inset-right)`（[style.css](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/style.css#L424)）。

---

### 6. 窄屏是否可能横向溢出 — **通过**

- 全局启用 `box-sizing: border-box; min-width: 0; overflow-wrap: anywhere`（[style.css](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/style.css#L25-L30)），双列网格统一使用 `repeat(2, minmax(0, 1fr))`。
- 320px / 340px / 341px / 375px / 390px 关键断点核验：
  - **今日卡**：≤360px 缩窄为 `72px` 进度环 + `12px` 间距，320px 下文案列剩 `164px`，不压环、不溢出（[style.css](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/style.css#L1347-L1365)）。
  - **训练日历**：`.sheet-content:has(.calendar-panel)` 按 `clamp(0px, (100% - 7 * 44px) / 2, 20px)` 计算左右留白，341px 时留白各 `16.5px`、7 列各 `44px`，配合 `.calendar-day { min-width: 0 }`（[style.css](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/style.css#L1281-L1311)），320px–390px 均无横向溢出。
  - **教练对话页**：320px 下头部合计约 `233px ≤ 288px`，`.quick` 容器内横向滚动不撑破视口（[style.css](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/style.css#L978-L984)）。
- 轻量优化建议（非阻断）：`CoachPage` 的 `.coach-field`（[style.css](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/style.css#L242-L260)）在 320px 卡片内宽 `240px` 下左右合计约 `232px` 较紧凑，建议补 `flex-wrap: wrap` 以防系统字号放大时拥挤。

---

## 必须修复的问题清单

1. **修复今日页悬浮闪电按钮遮挡卡片**（[CoachButton.vue](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/components/CoachButton.vue#L13-L16)）：将 `.list-row` / `.training-settings-entry`（以及刷题页底部 `.category-card` 如需）加入避让选择器，并在 `recording` 表单页（[App.vue](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/App.vue#L631)）隐藏悬浮按钮（`v-if="(activeTab !== 'coach' || detail) && !recording"`）。
2. **对齐底栏五 Tab 文字基线与选中圆点间距**（[style.css](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/style.css#L364-L396)）：固定底栏图标占位盒高度（或让按钮底部对齐/统一图标槽位高 28px），使「教练」与左右四个 Tab 的文字保持同一水平基线，并调整底栏上/下内边距或指示点位置避免圆点紧贴文字和底边。
3. **保留教练「总结建议」进题并记录训练后的已生成结果**（[App.vue](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/App.vue#L443-L449)）：`openRecording()` 与 `closeRecording()` 调用 `navigate` 时透传 `{ summary: detail.value?.source === 'coach' }`，避免录入/编辑训练记录卸载 `<CoachPage>` 导致已生成的三块建议丢失。
4. **修复训练设置页误带今日推荐题上下文**（[App.vue](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/App.vue#L298-L300)）：在 `askCoach()` 中将 `activeTab.value === 'today'` 改为 `activeTab.value === 'today' && !trainingSettingsOpen.value`，避免在 `#/today/settings` 误带今日题进入教练。
5. **补齐教练对话页与日历按钮的左右安全区适配**（[style.css](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/style.css#L424)、[style.css](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/style.css#L967)）：`.chat` 左右 padding 使用 `max(16px, env(safe-area-inset-left))` / `max(16px, env(safe-area-inset-right))`，`.calendar-trigger` 的 `right` 使用 `max(20px, env(safe-area-inset-right))`。
6. **补做仓库级越界改动核验**：在可运行命令的环境中执行 `git status` / `git diff --stat`，确认 `backend/`、`public/manifest.webmanifest`、`public/icons/` 与 `AlgoFlow-爬虫/` 确无改动。
