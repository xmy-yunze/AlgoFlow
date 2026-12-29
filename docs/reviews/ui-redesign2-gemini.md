# AlgoFlow 第二轮视觉重做代码审查报告

审查依据：[dev-ui-task2.md](file:///Users/xiongmengyao/Desktop/AlgoFlow/docs/dev-ui-task2.md)、[ui-redesign2-done.md](file:///Users/xiongmengyao/Desktop/AlgoFlow/docs/dev/ui-redesign2-done.md)、效果图（[ui2-preview.html](file:///Users/xiongmengyao/Desktop/AlgoFlow/docs/dev/ui2-preview.html)、[ui2-preview3.html](file:///Users/xiongmengyao/Desktop/AlgoFlow/docs/dev/ui2-preview3.html)）、`src/` 全部代码及 `docs/dev/ui2-shots/` 截图。

---

## 1. 功能逻辑是否零改动 — **通过**

- **数据结构**：[recommendations.js](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/lib/recommendations.js)、[practice.js](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/lib/practice.js) 与题库导出（[problems.js](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/data/problems.js)、[topics.js](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/data/topics.js)）均保持原 12 字段训练记录与 `version: 1` 状态结构不变。
- **localStorage 键**：仅保留原有的 `algoflow:v1:learning`、`algoflow:v1:training-choice`、`algoflow:celebration-day`（[recommendations.js](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/lib/recommendations.js#L4)、[App.vue](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/App.vue#L56-L65)、[clearData.js](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/lib/clearData.js#L1)）。教练对话记录仅存于组件内存（[CoachChat.vue](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/pages/CoachChat.vue#L8)），未侵入原有存储键。
- **备份格式**：导出结构（`schemaVersion: 1`）与导入校验/合并策略（[App.vue](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/App.vue#L311-L322)、[backupImport.js](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/lib/backupImport.js)）未改动。
- **路由 hash**：原有 `#/today`、`#/today/settings`、`#/practice`、`#/practice/library`、`#/review`、`#/profile`、`#/profile/topics` 及 `problem`/`record` 路由全部保留；按 2026-12-29 追加需求新增 `#/coach`，并通过 `history.replaceState` 兼容跳转旧路径 `#/profile/coach`（[App.vue](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/App.vue#L397-L404)）。
- **coachApi 接口与超时**：[coachApi.js](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/lib/coachApi.js) 保留 `TIMEOUT_MS = 60000`、`NOTE_LIMIT = 200`、12 字段 `toCoachSession` 及原 `health` / `analysis` / `recommend` / `reviewPlan` 四个接口；按追加需求新增 60 秒超时的 `chat` 方法（[coachApi.js](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/lib/coachApi.js#L65)）。
- **统计计算**：[statistics.js](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/lib/statistics.js)、[dailyActivity.js](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/lib/dailyActivity.js)、[trainingHeatmap.js](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/lib/trainingHeatmap.js)、[trainingLog.js](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/lib/trainingLog.js) 零改动；[LearningStatistics.vue](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/components/LearningStatistics.vue#L13-L28) 当前专题覆盖率与独立 AC 计算口径一致。

---

## 2. 是否越界改 `backend/`、`public/manifest`、图标、`AlgoFlow-爬虫/` — **部分**

- **`backend/`（属文档追加需求，非原禁止项意义上的越界，但存在前后规范冲突与一处逻辑风险）**：
  - [dev-ui-task2.md](file:///Users/xiongmengyao/Desktop/AlgoFlow/docs/dev-ui-task2.md#L42) 前半段写「不改 `backend/`」，但文末「AI 教练独立对话页（用户 2026-12-29 确认）」第 5 条（[dev-ui-task2.md](file:///Users/xiongmengyao/Desktop/AlgoFlow/docs/dev-ui-task2.md#L67)）明确要求后端新增 `POST /api/coach/chat` 及测试。
  - 核查 [CoachController.java](file:///Users/xiongmengyao/Desktop/AlgoFlow/backend/src/main/java/cn/algoflow/coach/CoachController.java)、[Models.java](file:///Users/xiongmengyao/Desktop/AlgoFlow/backend/src/main/java/cn/algoflow/coach/Models.java)、[CoachModel.java](file:///Users/xiongmengyao/Desktop/AlgoFlow/backend/src/main/java/cn/algoflow/coach/CoachModel.java)、[CoachAiService.java](file:///Users/xiongmengyao/Desktop/AlgoFlow/backend/src/main/java/cn/algoflow/coach/CoachAiService.java)、[CoachService.java](file:///Users/xiongmengyao/Desktop/AlgoFlow/backend/src/main/java/cn/algoflow/coach/CoachService.java)：改动严格收敛于 `chat` 接口，原有接口、50 秒超时预算、环境变量密钥读取与禁日志设置（`logRequests(false).logResponses(false)`）未破坏。
  - **额外风险提示**：[CoachModel.java](file:///Users/xiongmengyao/Desktop/AlgoFlow/backend/src/main/java/cn/algoflow/coach/CoachModel.java#L204) 的正则拦截了回答正文中所有 `《...》` 与常见平台题号，若模型在讲解当前题目时自然提及题名或题号，会误触发 `RULE_FALLBACK`。
- **`public/manifest` 与 PWA 配置**：[manifest.webmanifest](file:///Users/xiongmengyao/Desktop/AlgoFlow/public/manifest.webmanifest)、[index.html](file:///Users/xiongmengyao/Desktop/AlgoFlow/index.html)、[favicon.svg](file:///Users/xiongmengyao/Desktop/AlgoFlow/public/favicon.svg) 均保持原样未改。
- **图标与 `AlgoFlow-爬虫/` 核验受限说明**：因本次只读审查禁止运行命令（未执行 `git status` / `git diff`），无法对 `public/icons/*.png` 二进制文件与 `AlgoFlow-爬虫/` 全目录做变更集核对，仅确认 `src/` 无相关越界引用且 [ui-redesign2-done.md](file:///Users/xiongmengyao/Desktop/AlgoFlow/docs/dev/ui-redesign2-done.md#L33) 声明未改动；建议合并前用 `git status` 最终复核。

---

## 3. 是否新增依赖 — **通过**

- [package.json](file:///Users/xiongmengyao/Desktop/AlgoFlow/package.json) 仅包含 `vue` 及开发依赖 `@vitejs/plugin-vue`、`vite`，无新增前端依赖。
- [backend/build.gradle](file:///Users/xiongmengyao/Desktop/AlgoFlow/backend/build.gradle) 无新增后端依赖。
- 图标（[Bolt.vue](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/components/Bolt.vue)、[AppShell.vue](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/components/AppShell.vue)、[CategoryGrid.vue](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/components/CategoryGrid.vue)）与统计图表（[Ring.vue](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/components/Ring.vue)、`.ratio`）均为内联 SVG 与纯 CSS 实现。

---

## 4. 现有功能入口是否齐全无删减 — **通过**

- **底栏**：五 Tab（今日 / 刷题 / 教练 / 记录 / 我的）齐全（[AppShell.vue](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/components/AppShell.vue#L5-L11)）。
- **今日页**：日期日历入口、进度环与连续打卡、今日推荐卡（进入详情 + 「问教练：这题该怎么入手？」）、已练/独立 AC 双列概览、调整学习专题与难度设置入口、无候选提示、完成庆祝弹窗齐全（[App.vue](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/App.vue#L755-L810)）。
- **刷题与题库**：分层专题标签、难度分段、随机抽题/重新抽题/无候选态、浏览全部入口、双列分类卡、全库搜索、难度/平台筛选、加载更多齐全（[PracticePage.vue](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/pages/PracticePage.vue)、[ProblemLibrary.vue](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/components/ProblemLibrary.vue)）。
- **记录页**：三列摘要、四项筛选分段、去重记录列表与空态齐全（[ReviewPage.vue](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/pages/ReviewPage.vue)）。
- **我的与统计页**：头像区、当前专题/总覆盖率进度卡（含「查看全部」与未设专题时的设置入口）、训练档案/AI 教练/专题统计/训练设置 4 条入口、导出 JSON / 备份导入预览合并 / 清空全部数据二次确认、8 大类完整统计页齐全（[App.vue](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/App.vue#L835-L944)、[LearningStatistics.vue](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/components/LearningStatistics.vue)）。
- **AI 教练**：独立对话页（在线状态、快捷提问、上下文提示、清空对话、发送、「总结建议」入口）与总结建议页（30/60/90 分段、自定义分钟、不发送笔记开关、生成/重试、三块结果卡、推荐题跳转、7 天计划）齐全（[CoachChat.vue](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/pages/CoachChat.vue)、[CoachPage.vue](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/pages/CoachPage.vue)）。
- **题目详情与表单**：题目信息、推荐理由、「卡住了？问教练」4 快捷入口、查看原题、记录/重新训练、历史记录查看/编辑/删除（含确认弹窗）与表单全字段、未保存离开拦截齐全（[App.vue](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/App.vue#L681-L753)、[PracticeForm.vue](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/components/PracticeForm.vue)）。

---

## 5. 视觉是否达到任务要求 — **部分**

### 达标项
- **参考组合与设计系统落地**：背景 `#F2F2F7`、纯白卡片 `20px` 圆角、`0 2px 12px rgba(0,0,0,0.04)` 阴影、主色 `#6C4CF1`→`#8B5CF6` 渐变、状态色（`#22C55E` / `#F59E0B` / `#EF4444`）、4px 倍数间距（20px 页边距/卡内边距、16px 卡间距）、`tabular-nums` 四级字体层级均按规范实现（[style.css](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/style.css#L1-L115)）。
- **激励与图表**：今日页渐变英雄区 + 粗描边动画进度环 + 火焰连续天数 + 达标庆祝态（[today.png](file:///Users/xiongmengyao/Desktop/AlgoFlow/docs/dev/ui2-shots/today.png)）；主按钮 56px 厚实按压边（`border-bottom: 4px` + 按下下沉 2px）；统计页无原生 `<progress>`，使用手写 SVG 环 + CSS 独立 AC 绿条 + 28–32px 大数字（[statistics.png](file:///Users/xiongmengyao/Desktop/AlgoFlow/docs/dev/ui2-shots/statistics.png)）。
- **底栏与安全区**：毛玻璃半透明五栏底栏、内联 SVG 图标选中填充主色 + 底部圆点、居中闪电 logo 放大突出、底栏/页面/弹层/对话页均做安全区与 `visualViewport` 键盘适配（[style.css](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/style.css#L313-L359)、[CoachChat.vue](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/pages/CoachChat.vue#L14-L23)）。
- **触控目标与状态齐全**：全局交互元素 `min-height: 44px; min-width: 44px`，主按钮 `56px`；空态、错误态、加载骨架屏与旋转指示、禁用态、按压反馈均已覆盖。
- **教练页三块卡片与 mode 徽标**：三块结果卡均带编号圆点 `.coach-step`、标题与各自 `AI` / `规则版` 徽标，7 天计划使用竖向时间线并灰显休息日（[summary.png](file:///Users/xiongmengyao/Desktop/AlgoFlow/docs/dev/ui2-shots/summary.png)、[timeline.png](file:///Users/xiongmengyao/Desktop/AlgoFlow/docs/dev/ui2-shots/timeline.png)）。
- **第一轮 5 处瑕疵均已修复**：筛选下拉框边框（[style.css](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/style.css#L851-L860)）、「我的」页四行彩色圆底图标（[profile.png](file:///Users/xiongmengyao/Desktop/AlgoFlow/docs/dev/ui2-shots/profile.png)）、移除压文字插画、间距统一、日历弹窗临界宽度适配。

### 未达标 / 缺陷项
1. **记录表单页显示悬浮 AI 按钮并遮挡选项卡片**：[App.vue](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/App.vue#L672) 条件 `v-if="activeTab !== 'coach' || detail"` 在进入记录表单（`recording && detail`）时仍渲染 `CoachButton`。在 [form.png](file:///Users/xiongmengyao/Desktop/AlgoFlow/docs/dev/ui2-shots/form.png) 中紫色悬浮按钮直接压在「参考题解后完成 / 尝试」选项卡片上，既遮挡交互区，又容易导致误触跳离未保存表单；同时 [CoachButton.vue](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/components/CoachButton.vue#L14-L23) 避让逻辑未覆盖 `fieldset label` / 列表项 / 分类卡，且未监听 `v-show` Tab 切换，导致在 [practice.png](file:///Users/xiongmengyao/Desktop/AlgoFlow/docs/dev/ui2-shots/practice.png)、[profile.png](file:///Users/xiongmengyao/Desktop/AlgoFlow/docs/dev/ui2-shots/profile.png)、[statistics.png](file:///Users/xiongmengyao/Desktop/AlgoFlow/docs/dev/ui2-shots/statistics.png) 上遮挡卡片内容或统计环边缘。
2. **题目详情页顶部最近结果徽标漏掉 `TLE` 状态色**：[App.vue](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/App.vue#L694-L699) 仅绑定了 `passed`（AC）与 `wrong`（WA），漏掉 `timeout: detailSessions[0].verdict === 'TLE'`，导致 `TLE` 在详情顶部显示为紫色而非琥珀色，与下方历史记录及记录页不一致。
3. **删除确认弹窗取消按钮缺失按钮样式**：[ConfirmDialog.vue](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/components/ConfirmDialog.vue#L44) 的确认按钮使用 `.dangerous`（56px 高、浅红底、16px 圆角），而取消按钮未加 `.secondary-button`，仅呈现无边框透明 44px 文字按钮，与删除按钮高度和视觉重量严重失衡。
4. **第一轮样式包袱与图标颜色轻微残留**：[App.vue](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/App.vue#L29-L30) 残留未使用的 `SmoothSelect`/`TopicPicker` 导入；[TopicPicker.vue](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/components/TopicPicker.vue#L51-L52) 仍引用已删除的旧 CSS 变量（`--field-border`、`--accent-line` 等）；[ProblemLibrary.vue](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/components/ProblemLibrary.vue#L150) 的返回按钮仍用固定深蓝灰描边的 `back.svg` 搭配紫色文字；[style.css](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/style.css#L383) `.calendar-trigger` 的 `right: 20px` 未适配 `env(safe-area-inset-right)`。

---

## 6. 窄屏是否可能横向溢出 — **通过**

- 全局设定 `* { box-sizing: border-box; min-width: 0; }` 与 `:root { overflow-wrap: anywhere; }`（[style.css](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/style.css#L26-L31)），所有双列/三列网格均采用 `minmax(0, 1fr)` 或 `1fr`。
- 横向专题标签 `.topic-chips`（`margin-inline: -20px` 贴齐 20px 卡片内边距 + `overflow: auto`）与对话快捷提问 `.quick` 均在容器内部滚动，不撑破文档宽度。
- 日历弹层内容区使用 `padding: 16px clamp(4px, calc((100vw - 308px) / 2), 20px) 24px` 配合 `repeat(7, minmax(0, 1fr))` 与 `.calendar-day { min-width: 0 }`（[style.css](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/style.css#L1218-L1244)），在 320px 宽度下精确保留 7 × 44px 且无横向溢出；气泡提示坐标经 `Math.max/Math.min` 钳制在容器内（[TrainingCalendar.vue](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/components/TrainingCalendar.vue#L15)）。
- **两处不触发溢出但值得顺手修正的窄屏 CSS 细节**：
  1. [style.css](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/style.css#L667) `.topic-progress .ring { width: 76px }` 权重 `(0,2,0)` 高于 `@media (max-width: 360px)` 中的 `.ring { width: 72px }`（权重 `(0,1,0)`），360px 以下专题卡片环未按预期缩小。
  2. `.mode-badge` 与 `.library-completed` 未声明 `flex: none; white-space: nowrap;`，极端长标题下徽标文字可能纵向折行。

---

## 必须修复的问题清单

1. **记录表单页隐藏悬浮 AI 按钮并补齐悬浮按钮避让逻辑**
   - 文件：[App.vue](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/App.vue#L672)、[CoachButton.vue](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/components/CoachButton.vue#L11-L25)
   - 修复：将 `CoachButton` 渲染条件改为 `v-if="(activeTab !== 'coach' || detail) && !recording"`，避免在填写训练记录表单时遮挡选项卡片与误触跳离；同时在 `CoachButton.vue` 中对 `translateY` 偏移增加视口上下界夹紧，并在页面切换后触发重算，防止遮挡卡片核心内容或被堆叠按钮顶出视口。

2. **补齐题目详情页顶部 `TLE` 结果徽标状态类**
   - 文件：[App.vue](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/App.vue#L694-L699)
   - 修复：在 `.verdict` 的 `:class` 中补充 `timeout: detailSessions[0].verdict === 'TLE'`，与历史记录及记录页的琥珀色状态保持一致。

3. **统一删除确认弹窗 (`ConfirmDialog`) 左右按钮视觉层级**
   - 文件：[ConfirmDialog.vue](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/components/ConfirmDialog.vue#L44)
   - 修复：为取消按钮添加 `class="secondary-button"`（或为 `.confirm-actions button` 统一 56px 高度与圆角底色），消除左右按钮高度与视觉失衡。

4. **清理第一轮残留死代码与未统一图标样式**
   - 文件：[App.vue](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/App.vue#L29-L30)、[TopicPicker.vue](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/components/TopicPicker.vue)、[ProblemLibrary.vue](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/components/ProblemLibrary.vue#L150)、[style.css](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/style.css#L383)
   - 修复：移除 `App.vue` 中未使用的 `SmoothSelect` / `TopicPicker` 导入；删除或清理仍依赖旧 CSS 变量的 `TopicPicker.vue`；将 `ProblemLibrary.vue` 的 `back.svg` 替换为继承 `currentColor` 的内联 SVG 或文本 `‹`；顺手将 `.calendar-trigger` 的 `right` 改为 `max(20px, env(safe-area-inset-right))`、为 `.mode-badge`/`.library-completed` 添加 `flex: none; white-space: nowrap;`、并在 `@media (max-width: 360px)` 补齐 `.topic-progress .ring` 选择器权重。

5. **（合并前必核）核对 `backend/`、`public/icons/` 与 `AlgoFlow-爬虫/` 变更范围及聊天校验正则**
   - 文件：[CoachModel.java](file:///Users/xiongmengyao/Desktop/AlgoFlow/backend/src/main/java/cn/algoflow/coach/CoachModel.java#L204)
   - 说明：执行 `git status --short` 确认 `public/icons/` 与 `AlgoFlow-爬虫/` 确无改动；并评估 `CoachModel.chat` 中禁止正文出现 `《...》` / 平台题号的正则是否过于严格（当前题名在讲解中被模型引用时会被误降级为 `RULE_FALLBACK`）。
