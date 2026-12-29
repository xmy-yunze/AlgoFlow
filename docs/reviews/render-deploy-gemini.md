# AlgoFlow 代码审查报告

> 审查范围：[dev-render-task.md](file:///Users/xiongmengyao/Desktop/AlgoFlow/docs/dev-render-task.md)、[render-deploy-done.md](file:///Users/xiongmengyao/Desktop/AlgoFlow/docs/dev/render-deploy-done.md) 及 `src/` 全部源码（辅以核对 [package.json](file:///Users/xiongmengyao/Desktop/AlgoFlow/package.json)、[index.html](file:///Users/xiongmengyao/Desktop/AlgoFlow/index.html)、[manifest.webmanifest](file:///Users/xiongmengyao/Desktop/AlgoFlow/public/manifest.webmanifest)、[Dockerfile](file:///Users/xiongmengyao/Desktop/AlgoFlow/Dockerfile)、[.dockerignore](file:///Users/xiongmengyao/Desktop/AlgoFlow/.dockerignore)、[render.yaml](file:///Users/xiongmengyao/Desktop/AlgoFlow/render.yaml) 与相关 `backend/` 文件）。  
> 口径说明：本轮任务文档 [dev-render-task.md](file:///Users/xiongmengyao/Desktop/AlgoFlow/docs/dev-render-task.md) 的实际目标是「后端部署到 Render 免费档 + 前端冷启动超时与唤醒状态适配」，下文同时对照本轮任务要求与全部 6 项审查条目逐一核验。

---

## 1. 功能逻辑是否零改动 — **部分**

- **数据结构（无改动）**：学习状态 v1 结构（[recommendations.js](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/lib/recommendations.js#L7)）与 12 字段训练记录结构（[practice.js](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/lib/practice.js#L11-L20)）保持不变。
- **localStorage 键（无改动）**：仅使用既有 3 个键 `algoflow:v1:learning`（[recommendations.js](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/lib/recommendations.js#L4)）、`algoflow:v1:training-choice`（[App.vue](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/App.vue#L56-L64)）、`algoflow:celebration-day`（[App.vue](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/App.vue#L178-L186)），与 [clearData.js](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/lib/clearData.js#L1) 完全一致。
- **备份格式（无改动）**：导出维持 `schemaVersion: 1` 及 `{ schemaVersion, exportedAt, learning, trainingChoice }`（[App.vue](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/App.vue#L263-L274)）；导入校验与按 ID 合并、冲突保留本地策略未改动（[backupImport.js](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/lib/backupImport.js#L20-L39)）。
- **路由 hash（无改动）**：`#/today`、`#/today/settings`、`#/practice`、`#/practice/library`、`#/coach`（含 `#/profile/coach` 兼容重定向及 `history.state.summary`）、`#/review`、`#/profile`、`#/profile/topics`、`.../problem`、`.../record` 均未改动（[App.vue](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/App.vue#L318-L353)）。
- **统计计算（无改动）**：[statistics.js](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/lib/statistics.js)、[dailyActivity.js](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/lib/dailyActivity.js)、[trainingLog.js](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/lib/trainingLog.js)、[trainingHeatmap.js](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/lib/trainingHeatmap.js) 均无逻辑改动。
- **coachApi 接口与超时（受控改动）**：
  - 5 个接口路径（`/health`、`/coach/analysis`、`/coach/recommend`、`/coach/review-plan`、`/coach/chat`）与入出参组装（`toCoachSession`、`buildCoachPayload`）零改动（[coachApi.js](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/lib/coachApi.js#L45-L65)），符合 [dev-render-task.md](file:///Users/xiongmengyao/Desktop/AlgoFlow/docs/dev-render-task.md#L17) 禁止项。
  - **超时已按任务调整**：[coachApi.js](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/lib/coachApi.js#L3) 将 `TIMEOUT_MS` 设为 `135000`（135 秒），并在 [CoachChat.vue](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/pages/CoachChat.vue#L30-L46) 与 [CoachPage.vue](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/pages/CoachPage.vue#L116) 增加了冷启动唤醒文案与健康检查状态处理。该改动属于 [dev-render-task.md](file:///Users/xiongmengyao/Desktop/AlgoFlow/docs/dev-render-task.md#L13) 第 8 条明确要求，不属于违规改动，但严格按「超时零改动」口径属于有预期变更。
  - **发现的状态逻辑瑕疵**：
    1. 在 [CoachChat.vue](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/pages/CoachChat.vue#L149) 中，等待气泡条件为 `!checking && !online ? '服务唤醒中，首次约 1 分钟' : '正在思考…'`。当用户刚进入页面、首次 `/api/health` 仍在冷启动（`checking === true`）时立即提问，气泡会显示「正在思考…」而非唤醒提示（仅顶栏有唤醒文案）。
    2. 在 [CoachChat.vue](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/pages/CoachChat.vue#L35-L49) 与 [CoachChat.vue](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/pages/CoachChat.vue#L124-L125) 中，服务已在线时窗口每次 `focus` 都会重新触发 `refresh()` 并将 `checking` 置为 `true`，导致顶栏短暂闪现「服务唤醒中，首次约 1 分钟」。

---

## 2. 是否越界改 backend/、public/manifest、图标、AlgoFlow-爬虫/ — **通过**

- **`backend/`（属本轮任务授权范围，不构成越界）**：[render-deploy-done.md](file:///Users/xiongmengyao/Desktop/AlgoFlow/docs/dev/render-deploy-done.md#L5-L15) 记录改动了 [settings.gradle](file:///Users/xiongmengyao/Desktop/AlgoFlow/backend/settings.gradle)、[WebConfiguration.java](file:///Users/xiongmengyao/Desktop/AlgoFlow/backend/src/main/java/cn/algoflow/coach/WebConfiguration.java)、[CoachHttpTest.java](file:///Users/xiongmengyao/Desktop/AlgoFlow/backend/src/test/java/cn/algoflow/coach/CoachHttpTest.java)，并在根目录新增 [Dockerfile](file:///Users/xiongmengyao/Desktop/AlgoFlow/Dockerfile)、[.dockerignore](file:///Users/xiongmengyao/Desktop/AlgoFlow/.dockerignore)、[render.yaml](file:///Users/xiongmengyao/Desktop/AlgoFlow/render.yaml)。上述改动均对应 [dev-render-task.md](file:///Users/xiongmengyao/Desktop/AlgoFlow/docs/dev-render-task.md#L6-L11) 第 1–5 条明确要求；密钥未写入任何文件/镜像，CORS 关闭凭证且精确放行正式站与开发源。
- **`public/manifest` 与 PWA 配置（未改动）**：[manifest.webmanifest](file:///Users/xiongmengyao/Desktop/AlgoFlow/public/manifest.webmanifest) 与 [index.html](file:///Users/xiongmengyao/Desktop/AlgoFlow/index.html#L4-L15) 未见改动（`theme_color` 仍保留原值 `#F7F9FD`），符合 [dev-render-task.md](file:///Users/xiongmengyao/Desktop/AlgoFlow/docs/dev-render-task.md#L18)。
- **图标与 `AlgoFlow-爬虫/`**：[.dockerignore](file:///Users/xiongmengyao/Desktop/AlgoFlow/.dockerignore#L11) 已排除 `AlgoFlow-爬虫/`，[render-deploy-done.md](file:///Users/xiongmengyao/Desktop/AlgoFlow/docs/dev/render-deploy-done.md) 变更清单中未涉及图标文件与爬虫目录。（注：受本次只读不执行命令约束，未运行 `git status`/`git diff` 对二进制图标和 `AlgoFlow-爬虫/` 目录做文件系统级 diff 核验。）

---

## 3. 是否新增依赖 — **通过**

- 前端 [package.json](file:///Users/xiongmengyao/Desktop/AlgoFlow/package.json#L11-L17) 仅包含 `vue`、`@vitejs/plugin-vue`、`vite`，无任何新增运行期或开发期依赖。
- 后端 [build.gradle](file:///Users/xiongmengyao/Desktop/AlgoFlow/backend/build.gradle#L12-L19) 仅包含既有 Spring Boot Web/Validation、LangChain4j 及测试依赖，无新增依赖。

---

## 4. 现有功能入口是否齐全无删减 — **通过**

- **主导航与全局入口**：底部 5 Tab（今日、刷题、教练、记录、我的，[AppShell.vue](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/components/AppShell.vue#L5-L11)）、非教练主页/详情页的悬浮 AI 教练按钮（[App.vue](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/App.vue#L469)）、各页训练日历弹窗入口（[StudyActivity.vue](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/components/StudyActivity.vue#L12)、[App.vue](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/App.vue#L470-L476)）齐全。
- **今日页**：连续打卡与今日进度圆环、今日推荐卡（开始/回顾 + 问教练）、已练/独立 AC 概览、调整学习专题与难度（[TrainingSettingsPage.vue](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/pages/TrainingSettingsPage.vue)）、完成庆祝弹窗（[CompletionCelebration.vue](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/components/CompletionCelebration.vue)）齐全。
- **刷题与题库**：多级专题与难度筛选、随机抽题/重抽/空态（[PracticePage.vue](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/pages/PracticePage.vue)）、专题九宫格与完整题库搜索/分级浏览/难度与平台筛选/分页加载（[ProblemLibrary.vue](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/components/ProblemLibrary.vue)）齐全。
- **题目详情与训练记录**：来源与自定分级、推荐理由、4 个快捷问教练、外链查看原题、记录/重新训练表单（含未保存离开拦截，[PracticeForm.vue](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/components/PracticeForm.vue)）、历史记录查看/编辑/删除（二次确认，[ConfirmDialog.vue](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/components/ConfirmDialog.vue)）齐全。
- **AI 教练与记录/我的**：对话页（含「总结建议」入口、3 个快捷提问、清空对话，[CoachChat.vue](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/pages/CoachChat.vue)）、总结建议页（时长预设与自定义、不发送笔记开关、三块结果卡与进入题目，[CoachPage.vue](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/pages/CoachPage.vue)）、训练记录四维筛选（[ReviewPage.vue](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/pages/ReviewPage.vue)）、全部专题统计（[LearningStatistics.vue](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/components/LearningStatistics.vue)）、JSON 导出/导入预览合并/清空数据（[App.vue](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/App.vue#L761-L780)、[BackupImport.vue](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/components/BackupImport.vue)、[ClearDataDialog.vue](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/components/ClearDataDialog.vue)）均完整无删减。

---

## 5. 视觉是否达到任务要求 — **部分**

- **已达标部分**：
  - **Apple 健康骨架**：灰底白卡分组（`--fill: #f2f2f7`、`border-radius: 20px`）、列表分隔线、圆底图标 + 右箭头、毛玻璃底部导航栏与二级详情页隐藏 Tabbar（[style.css](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/style.css#L7-L16)、[style.css](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/style.css#L302-L329)）。
  - **多邻国进度激励**：主按钮 3D 底部厚边与按压下沉反馈（[style.css](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/style.css#L254-L263)）、火焰连续打卡天数与今日 0/1 圆环（[StudyActivity.vue](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/components/StudyActivity.vue)）、烟花庆祝弹窗（[CompletionCelebration.vue](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/components/CompletionCelebration.vue)）。
  - **Keep 统计**：SVG 进度圆环 + 绿条独立 AC 占比 + 各专题覆盖率列表（[Ring.vue](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/components/Ring.vue)、[LearningStatistics.vue](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/components/LearningStatistics.vue)）。
  - **留白、字体层级与触控目标主体**：页面 16px 节奏、卡片 20px 内边距、`h1 34px / h2 22px / h3 17px / p 15px / small 13px` 配合 `tabular-nums`；全局 `button, a, summary` 强制 `min-width: 44px; min-height: 44px`，主按钮 `56px`（[style.css](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/style.css#L113-L116)、[style.css](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/style.css#L244-L253)）。
  - **教练页三块卡片与 mode 徽标**：[CoachPage.vue](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/pages/CoachPage.vue#L146-L265) 完整呈现「1 薄弱专题分析」「2 推荐题」「3 7 天复习计划」三块卡片，每块均带 `.mode-badge` 区分 `AI`（紫底）与 `规则版`（黄底），并含骨架屏、预览态、错误重试态与冷启动唤醒提示。
- **未达标 / 明显缺口**：
  1. **Notion 配色未落实且存在底色不统一**：[style.css](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/style.css#L2-L16) 整体为高饱和蓝紫主色（`#6c4cf1`）+ 紫色渐变（`#6c4cf1 → #8b5cf6`）+ iOS 浅灰底（`#f2f2f7`），与 Notion 克制纸感中性配色差异明显；同时 [CompletionCelebration.vue](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/components/CompletionCelebration.vue#L40) 使用 `#F7F9FDdd`，与 `--fill: #f2f2f7` 不一致。
  2. **教练对话错误态无视觉区分**：[CoachChat.vue](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/pages/CoachChat.vue#L146-L148) 仅绑定 `:class="m.role"`，未绑定 `m.error`，导致超时/断网后的错误回复与普通 AI 回复样式完全一致，且无重试按钮。
  3. **辅助文案对比度不足**：`--muted: #8a8a93`（[style.css](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/style.css#L10)）在白底（`#fff`）对比度约 3.47:1、在灰底（`#f2f2f7`）约 3.10:1，低于 WCAG AA（4.5:1），覆盖离线灰显状态、副标题与全部 `small` 提示。
  4. **横向安全区覆盖不全**：[style.css](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/style.css#L984) 中 `.chat` 左右内边距固定 `16px`，[style.css](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/style.css#L346) 中 `.fab` 与 [style.css](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/style.css#L358-L360) 中 `.calendar-trigger` 的 `right` 未叠加 `env(safe-area-inset-right)`，横屏刘海屏下存在贴边风险。
  5. **组件样式细节与残留死变量**：[ConfirmDialog.vue](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/components/ConfirmDialog.vue#L44) 取消按钮缺少按钮类（44px 透明文字按钮），与同排 `.dangerous`（56px 粉红圆角按钮）高度与权重不齐；未渲染但仍被导入的 [TopicPicker.vue](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/components/TopicPicker.vue#L51) 引用了 5 个不存在的 CSS 变量（`--field-border`、`--field-radius`、`--field-bg`、`--accent-line`、`--r-lg`）。

---

## 6. 窄屏是否可能横向溢出 — **通过**

- **全局防护**：[style.css](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/style.css#L28-L33) 已设置 `:root { overflow-wrap: anywhere }` 与 `* { box-sizing: border-box; min-width: 0 }`，长题号/英文词/URL 不会撑破 flex 或 grid 容器。
- **关键窄屏（320px–375px）核验**：
  - 底部 5 Tab（[style.css](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/style.css#L302-L322)）最小总宽 `5×44 + 16 = 236px`；
  - 难度分段 / 记录筛选 4 键最小总宽 `4×44 + 8 = 184px`；
  - 专题横向标签 `.topic-chips`（[style.css](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/style.css#L628-L635)，负边距 `-20px` 精确匹配父容器 `padding: 20px`）与教练快捷提问 `.quick`（[style.css](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/style.css#L1005-L1011)）均为容器内部横向滚动，不触发页面级溢出；
  - 训练日历 7 列通过 `.calendar-day { min-width: 0 }` 与 `.sheet-content:has(.calendar-panel)` 的 `clamp` 边距适配窄屏，tooltip 定位做了左右边界钳制（[TrainingCalendar.vue](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/components/TrainingCalendar.vue#L15)）；
  - 360px 以下媒体查询已收缩 `.hero`、`.ring`、`.chat header` 与网格间距（[style.css](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/style.css#L1249-L1294)）。
- **轻度排布提示（非横向溢出）**：`.coach-field`（[CoachPage.vue](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/pages/CoachPage.vue#L82-L98)）与 `.coach-preview > div`（[CoachPage.vue](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/pages/CoachPage.vue#L131-L145)）未设 `flex-wrap: wrap`，320px 叠加大字号时文字会被挤压折行，建议补充 `flex-wrap: wrap`。

---

## 必须修复的问题清单

1. **修复教练对话页冷启动提示边界与错误气泡态**（[CoachChat.vue](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/pages/CoachChat.vue#L35-L49)、[CoachChat.vue](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/pages/CoachChat.vue#L124-L125)、[CoachChat.vue](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/pages/CoachChat.vue#L146-L149)）
   - 为 `m.error` 气泡绑定错误样式类（例如告警色底/文字，与正常回复区分）并提供便捷重试方式。
   - 修正 `pending` 气泡判断条件：当 `!online`（含首次 `checking === true`）时应显示唤醒等待提示，而非退回「正在思考…」。
   - 当 `online` 已经为 `true` 时，`window` 重新 `focus` 触发的健康检查不要将顶栏切换为「服务唤醒中，首次约 1 分钟」。
2. **提升辅助文本对比度以达标 WCAG AA**（[style.css](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/style.css#L10)）
   - 将 `--muted` 从 `#8a8a93` 调深至在 `#fff` 与 `#f2f2f7` 上均满足 `>= 4.5:1`（如 `#63636e`）。
3. **补齐横向安全区适配**（[style.css](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/style.css#L344-L365)、[style.css](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/style.css#L984)）
   - 为 `.chat` 左右 `padding`、`.fab` 与 `.calendar-trigger` 的 `right` 补齐 `env(safe-area-inset-left)` / `env(safe-area-inset-right)`。
4. **对齐配色规范与弹窗/残留组件一致性**（[style.css](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/style.css#L2-L16)、[CompletionCelebration.vue](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/components/CompletionCelebration.vue#L40)、[ConfirmDialog.vue](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/components/ConfirmDialog.vue#L44)、[TopicPicker.vue](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/components/TopicPicker.vue#L51)）
   - 若坚持以「Notion 配色」作为验收基线，需替换当前高饱和紫罗兰渐变体系为中性克制配色；否则应明确更新视觉基线，并统一 `CompletionCelebration.vue` 的 `#F7F9FDdd` 背景色。
   - 为 `ConfirmDialog.vue` 取消按钮补充次级按钮样式，使取消/删除双按钮高度与视觉层级对齐。
   - 修复或清理未被渲染的 `TopicPicker.vue` 中未定义 CSS 变量（及 `App.vue` 中的冗余导入）。
