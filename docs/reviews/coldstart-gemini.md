# AlgoFlow 代码审查报告

## 审查范围
- 本轮任务文档：[dev-coldstart-task.md](file:///Users/xiongmengyao/Desktop/AlgoFlow/docs/dev-coldstart-task.md)
- 完成说明文档：[coldstart-done.md](file:///Users/xiongmengyao/Desktop/AlgoFlow/docs/dev/coldstart-done.md)
- 前端源码：`src/` 全部源码（含 [App.vue](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/App.vue)、[style.css](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/style.css)、`src/pages/*`、`src/components/*`、`src/lib/*`、`src/data/*`）、[package.json](file:///Users/xiongmengyao/Desktop/AlgoFlow/package.json)、[index.html](file:///Users/xiongmengyao/Desktop/AlgoFlow/index.html)、[manifest.webmanifest](file:///Users/xiongmengyao/Desktop/AlgoFlow/public/manifest.webmanifest) 与 [coldstart.test.js](file:///Users/xiongmengyao/Desktop/AlgoFlow/tests/coldstart.test.js)

---

## 逐条核对结论

### 1) 功能逻辑是否零改动（数据结构、localStorage 键、备份格式、路由 hash、coachApi 接口与超时、统计计算）
**结论：部分**

- **数据结构（通过）**：学习状态结构（[recommendations.js](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/lib/recommendations.js#L7)）、训练记录 12 字段结构（[practice.js](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/lib/practice.js#L16)）及训练选择结构（[trainingChoice.js](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/lib/trainingChoice.js#L5-L11)）保持不变。
- **localStorage 键（通过）**：仍为 `algoflow:v1:learning`、`algoflow:v1:training-choice`、`algoflow:celebration-day` 三键（[clearData.js](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/lib/clearData.js#L1)、[recommendations.js](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/lib/recommendations.js#L4)、[App.vue](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/App.vue#L63-L70)），无新增或改名。
- **备份格式（通过）**：导出仍为 `schemaVersion: 1` 的 JSON（[App.vue](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/App.vue#L276-L288)），导入解析与按 ID 冲突保留本地逻辑未变（[backupImport.js](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/lib/backupImport.js#L20-L39)）。
- **路由 hash（通过）**：`#/today`、`#/today/settings`、`#/practice`、`#/practice/library`、`#/coach`、`#/review`、`#/profile`、`#/profile/topics`、详情/记录子路由及 `#/profile/coach` 兼容跳转保持不变（[App.vue](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/App.vue#L334-L368)）。
- **统计计算（通过）**：[dailyActivity.js](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/lib/dailyActivity.js)、[statistics.js](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/lib/statistics.js)、[trainingLog.js](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/lib/trainingLog.js)、[trainingHeatmap.js](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/lib/trainingHeatmap.js) 逻辑完整无改动。
- **coachApi 接口与超时及本轮冷启动逻辑（部分）**：
  - 接口路径（`/api/health`、`/api/coach/analysis`、`/api/coach/recommend`、`/api/coach/review-plan`、`/api/coach/chat`）及 12 字段请求体契约零改动；`TIMEOUT_MS` 已按本轮任务要求统一改为 `150000`（150 秒）并覆盖响应体读取阶段（[coachApi.js](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/lib/coachApi.js#L3-L65)）。
  - 对话页分段等待文案（0–10 秒「教练思考中…」、10 秒「服务唤醒中，首次约 1 分钟…」、60 秒「快好了，再等一下…」）与超时/失败后可点击「重试」重发原请求且不重复插入用户消息均已实现（[useCoach.js](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/lib/useCoach.js#L73-L113)）。
  - **存在 2 处逻辑缺陷**：
    1. [CoachPage.vue](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/pages/CoachPage.vue#L10) 调用 `useCoachHealth()` 未传活跃态判断且未接出 `report`。而 [App.vue](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/App.vue#L854-L859) 将 `<CoachPage v-if="summaryOpen">` 置于 `<main v-show="!detail">` 内，导致从总结建议页点击推荐题进入详情页时（`summaryOpen` 仍为 `true`），`CoachPage` 未卸载，窗口每次 `focus` 仍在后台触发 `GET /api/health`（未落实“离开时取消未完成的检查”）；同时 `generate()` 成功或失败后未通过 `report` 同步更新顶部状态，可能出现刚生成成功却仍显示「离线」。
    2. [useCoach.js](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/lib/useCoach.js#L14-L18) 的 `refresh()` 在窗口重新获焦时无条件将已「在线」的状态重置为「唤醒中」，造成状态闪烁；且 `send(text)`（[useCoach.js](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/lib/useCoach.js#L59-L71)）内部未拦截 `pending.value === true`，外部通过 `defineExpose({ send })` 并发触发时会中止在途请求并遗留无回复气泡。

---

### 2) 是否越界改 backend/、public/manifest、图标、AlgoFlow-爬虫/
**结论：部分**

- 已直接核对 [manifest.webmanifest](file:///Users/xiongmengyao/Desktop/AlgoFlow/public/manifest.webmanifest) 与 [index.html](file:///Users/xiongmengyao/Desktop/AlgoFlow/index.html)，manifest 配置和图标引用正常未改；前端代码中无新增或变更后端路径、manifest 或图标引用的情况；[coldstart-done.md](file:///Users/xiongmengyao/Desktop/AlgoFlow/docs/dev/coldstart-done.md#L11) 声明未动后端与 manifest 图标。
- **审查边界说明**：因本次严格只读且禁止运行命令，无法执行 `git status` / `git diff` 直接核验 `backend/`、`public/icons/*` 二进制文件及 `AlgoFlow-爬虫/` 目录的工作区变更，需在可执行命令的环境中通过 `git status --short` 最终确认无越界修改。

---

### 3) 是否新增依赖
**结论：通过**

- [package.json](file:///Users/xiongmengyao/Desktop/AlgoFlow/package.json#L12-L18) 仅保留运行依赖 `vue`（`^3.5.44`）和开发依赖 `@vitejs/plugin-vue`（`^6.0.10`）、`vite`（`^8.3.6`），测试使用 Node 内置 `node:test`，零新增依赖。

---

### 4) 现有功能入口是否齐全无删减
**结论：通过**

- **底部五导航**（[AppShell.vue](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/components/AppShell.vue#L5-L11)）：今日、刷题、教练、记录、我的 5 个主入口齐全，进入详情/记录二级页自动隐藏。
- **全局入口**：悬浮 AI 教练按钮（[CoachButton.vue](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/components/CoachButton.vue)）、训练日历弹窗入口（[App.vue](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/App.vue#L639-L646)、[StudyActivity.vue](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/components/StudyActivity.vue#L12-L15)）。
- **各业务页入口**：
  - 今日页：打卡进度卡、每日推荐卡（开始/回顾训练 + 问教练）、已练/独立 AC 概览、调整专题与难度（[TrainingSettingsPage.vue](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/pages/TrainingSettingsPage.vue)）、完成庆祝弹窗（[CompletionCelebration.vue](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/components/CompletionCelebration.vue)）。
  - 刷题页：多级专题芯片 + 难度分段随机抽题、查看详情/重抽、专题题库 8 大分类与全文搜索/筛选（[PracticePage.vue](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/pages/PracticePage.vue)、[ProblemLibrary.vue](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/components/ProblemLibrary.vue)）。
  - 教练页：AI 对话（快捷提问、状态指示、错误重试、清空对话、切换总结建议）与总结建议（每日可用时间、不发送笔记开关、生成/重试、三块建议卡片及推荐题跳转）（[CoachChat.vue](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/pages/CoachChat.vue)、[CoachPage.vue](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/pages/CoachPage.vue)）。
  - 记录页与题目详情：三栏统计、四态筛选、外链原题、4 项快捷问教练、记录/编辑/删除训练记录（[ReviewPage.vue](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/pages/ReviewPage.vue)、[PracticeForm.vue](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/components/PracticeForm.vue)、[ConfirmDialog.vue](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/components/ConfirmDialog.vue)）。
  - 我的页：个人档案、专题训练进度与全部专题统计、4 项训练列表入口、导出/导入 JSON 备份与清空全部数据（[LearningStatistics.vue](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/components/LearningStatistics.vue)、[BackupImport.vue](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/components/BackupImport.vue)、[ClearDataDialog.vue](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/components/ClearDataDialog.vue)）。

---

### 5) 视觉是否达到任务要求
**结论：部分**

- **已达标项**：
  - **Apple 健康骨架 / 多邻国激励 / Keep 统计**：浅灰底 + 纯白 `20px` 圆角卡片 + 分组列表与毛玻璃底栏；渐变 Hero 卡 + 火焰连续打卡 + 环形进度 + 3D 底边主按钮 + 完成庆祝动效；覆盖率圆环 + 独立 AC 绿条 + 7 级热力图日历均已成型。
  - **字体层级与留白**：`34px / 22px / 17px / 15px / 13px` 梯级清晰，使用 `tabular-nums`，卡片内边距 `20px`、块间距 `16px`。
  - **触控目标与状态**：全局按钮/链接 `min-width: 44px; min-height: 44px`，主按钮 `56px`，输入框 `48px`；加载、骨架屏、空态、错误态、在线三态（黄/绿/灰）齐全。
  - **教练页三块卡片与 mode 徽标**：[CoachPage.vue](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/pages/CoachPage.vue#L166-L267) 完整呈现 1. 薄弱专题分析、2. 推荐题、3. 7 天复习计划三块卡片，每块头部均有 `AI` / `规则版` `.mode-badge`，降级时展示顶部规则版说明。
- **未达标 / 视觉缺陷项**：
  1. **本轮新增 `.chat-retry` 按钮无圆角**：[style.css](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/style.css#L1451-L1457) 未设置 `border-radius`，呈现尖锐直角矩形，与全站 `12px`/`16px`/`999px` 圆角体系不一致。
  2. **对话错误气泡文字告警色被层叠覆盖**：[CoachChat.vue](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/pages/CoachChat.vue#L77) 使用 `<p class="bubble" role="alert">`，[style.css](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/style.css#L281-L284) 定义 `[role='alert'] { color: #bc3333 }`，但后续同等优先级的 `.bubble`（[style.css](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/style.css#L1110-L1120)）将其 `color` 覆盖回 `var(--text-1)`（普通深黑色），削弱错误警示辨识度。
  3. **等待气泡内 spinner 基线未对齐**：[CoachChat.vue](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/pages/CoachChat.vue#L76) 中 `.coach-spinner`（[style.css](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/style.css#L1207-L1215)）未设置 `vertical-align: middle` 或容器 flex 居中，与同行中文等待文案垂直错位。
  4. **安全区适配不完整**：[style.css](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/style.css#L1084) 中 `.chat` 左右 `padding` 固定为 `16px`，未像 `.page-shell`（[style.css](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/style.css#L296-L297)）一样使用 `max(16px, env(safe-area-inset-left/right))`；`.calendar-trigger` 的 `right: 20px` 亦未兼顾横屏安全区。
  5. **Notion 配色偏离与背景色微差**：当前主视觉以高饱和紫色（`#6c4cf1` + 紫渐变 Hero）为主，而非低饱和 Notion 配色；且 [index.html](file:///Users/xiongmengyao/Desktop/AlgoFlow/index.html#L6) / [manifest.webmanifest](file:///Users/xiongmengyao/Desktop/AlgoFlow/public/manifest.webmanifest#L10-L11) 的 `theme-color`/`background_color`（`#F7F9FD`）与页面底色 `--fill: #f2f2f7`（[style.css](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/style.css#L7)）存在轻微色差。

---

### 6) 窄屏是否可能横向溢出
**结论：通过**

- 全局已设置 `* { box-sizing: border-box; min-width: 0 }` 与 `:root { overflow-wrap: anywhere }`（[style.css](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/style.css#L28-L33)），且 `@media (max-width: 360px)` 针对 Hero、圆环、对话顶栏、卡片网格和标题行做了窄屏收紧（[style.css](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/style.css#L1337-L1381)）。
- 底部 5 标签、4 项筛选分段器、2 列选项网格、日历 7 列网格（`minmax(0, 1fr)` + `.calendar-day { min-width: 0 }` + `clamp` 动态内边距）、专题横向芯片和快捷提问（局部 `overflow: auto`）在 320px 窄屏下均不会引发整页横向溢出。
- 非阻塞小提示：[CoachPage.vue](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/pages/CoachPage.vue#L146-L163) 的 `.coach-preview > div` 在 320px 屏下左右文字仅余约 7px，折行时因未设 `text-align: right` 排版略紧，但不溢出。

---

## 必须修复的问题清单

1. **修复 `.chat-retry` 按钮圆角缺失与错误气泡文字色覆盖（视觉缺陷）**
   - 位置：[style.css](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/style.css#L1110-L1120)、[style.css](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/style.css#L1451-L1457)
   - 修复：为 `.chat-retry` 补齐 `border-radius: 12px`（或 `999px`）以统一全站圆角体系；补充 `.bubble[role='alert'] { color: #bc3333; }`（或提高选择器权重）避免被 `.bubble` 覆盖回普通文本色；为 `.coach-spinner` 补充 `vertical-align: -4px` 或使等待气泡采用居中对齐。
2. **修复 `CoachPage` 离开后仍在后台预热及状态不同步（冷启动逻辑缺陷）**
   - 位置：[CoachPage.vue](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/pages/CoachPage.vue#L10-L66)、[App.vue](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/App.vue#L854-L859)
   - 修复：从 [App.vue](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/App.vue#L854) 向 `CoachPage` 传入 `:active="summaryOpen && !detail"` 并交给 `useCoachHealth(() => props.active)`，确保进入推荐题详情页时取消在途健康检查并移除 `focus` 监听；在 `generate()` 成功/失败后调用 `report(...)` 同步更新顶部在线状态。
3. **补齐 `.chat` 横屏左右安全区适配**
   - 位置：[style.css](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/style.css#L1084)
   - 修复：将 `.chat` 的左右内边距由固定 `16px` 调整为 `max(16px, env(safe-area-inset-right))` 与 `max(16px, env(safe-area-inset-left))`，与 `.page-shell` 保持一致。
4. **复核 `backend/`、图标与 `AlgoFlow-爬虫/` 的 Git 变更状态（只读审查遗留项）**
   - 因本轮禁止执行命令无法核对 `git status` / `git diff`，合并或部署前请执行 `git status --short` 确认仅改动前端 `src/`、`tests/` 与 `docs/`，未越界修改 `backend/`、`public/` 图标/manifest 及 `AlgoFlow-爬虫/`。
