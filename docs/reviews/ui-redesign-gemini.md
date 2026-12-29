# AlgoFlow 全界面视觉重做代码审查报告

## 审查汇总

| 核对项 | 结论 |
| --- | --- |
| 1) 功能逻辑零改动 | **通过** |
| 2) 未越界修改禁止目录与 PWA 配置 | **部分**（已静态核对 PWA/Manifest，受只读禁命令限制未能跑 `git status` 核验其余目录） |
| 3) 未新增依赖 | **通过** |
| 4) 现有功能入口齐全无删减 | **通过** |
| 5) 视觉是否达到任务要求 | **部分** |
| 6) 窄屏横向溢出风险 | **通过**（存在一处临界宽度紧贴风险，见第 6 项） |

---

## 逐项核对结果

### 1) 功能逻辑是否零改动 — **通过**

- **数据结构**：[recommendations.js](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/lib/recommendations.js#L5-L7) 的 `version: 1` 状态结构、[practice.js](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/lib/practice.js#L1-L30) 的 12 字段 Session 契约、[trainingChoice.js](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/lib/trainingChoice.js#L1-L12) 的训练选择结构均未改变。
- **localStorage 键**：仅保留 `algoflow:v1:learning`、`algoflow:v1:training-choice`、`algoflow:celebration-day`（见 [clearData.js](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/lib/clearData.js#L1)、[recommendations.js](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/lib/recommendations.js#L4)、[App.vue](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/App.vue#L53-L57)），无新增存储键。
- **备份格式**：导出保持 `{ schemaVersion: 1, exportedAt, learning, trainingChoice }`（[App.vue](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/App.vue#L198-L202)），导入校验与按 ID 合并/冲突保留本地逻辑未变（[backupImport.js](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/lib/backupImport.js#L1-L39)）。
- **路由 hash**：`#/today`、`#/today/settings`、`#/practice`、`#/practice/library`、`#/review`、`#/profile`、`#/profile/topics`、`#/profile/coach` 以及 `problem`/`record` 查询参数与 History UI 快照逻辑保持不变（[App.vue](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/App.vue#L209-L276)）。仅 `AppShell` 改为 `:secondary="!!detail"` 以在设置/题库/统计/教练页显示底栏，[App.vue](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/App.vue#L258) 的 `switchTab` 已完整处理上述子页切换。
- **coachApi 接口与超时**：[coachApi.js](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/lib/coachApi.js#L1-L64) 保留 `/health`、`/coach/analysis`、`/coach/recommend`、`/coach/review-plan`、`TIMEOUT_MS = 60000`、`NOTE_LIMIT = 200` 及 `AbortController` 取消机制；[CoachPage.vue](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/pages/CoachPage.vue#L1-L46) 请求编排与「不发送笔记」开关（`:true-value="false" :false-value="true"`）逻辑正确未变。
- **统计计算**：[statistics.js](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/lib/statistics.js#L1-L12)、[dailyActivity.js](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/lib/dailyActivity.js#L1-L26)、[trainingHeatmap.js](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/lib/trainingHeatmap.js#L1-L18)、[trainingLog.js](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/lib/trainingLog.js#L1-L9) 及 [LearningStatistics.vue](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/components/LearningStatistics.vue#L1-L15) 计算口径未变动；[StudyActivity.vue](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/components/StudyActivity.vue#L6-L8) 的进度环仅基于现有 `activity.todayPracticed` 做展示换算。

---

### 2) 是否越界改 `backend/`、`public/manifest`、图标、`AlgoFlow-爬虫/` — **部分**

- 已直接读取核对 [manifest.webmanifest](file:///Users/xiongmengyao/Desktop/AlgoFlow/public/manifest.webmanifest) 与 [index.html](file:///Users/xiongmengyao/Desktop/AlgoFlow/index.html)：两者均保留原有 `#F7F9FD` 主题色、图标路径、`start_url` 与 PWA meta，确未修改。
- [ui-redesign-done.md](file:///Users/xiongmengyao/Desktop/AlgoFlow/docs/dev/ui-redesign-done.md#L28) 声明未改动 `backend/`、`AlgoFlow-爬虫/`、图标与决策文档。
- **未能实测项**：因本轮审查禁止运行命令，无法执行 `git status` / `git diff` 交叉核验 `backend/`、`public/icons/`、`AlgoFlow-爬虫/` 目录在工作区中是否真正零变更，需在合并前补跑一次 `git status --short`。

---

### 3) 是否新增依赖 — **通过**

- [package.json](file:///Users/xiongmengyao/Desktop/AlgoFlow/package.json#L11-L18) 仅保留 `vue`、`@vitejs/plugin-vue`、`vite`，无任何新增运行时或开发依赖。
- `src/` 全部文件未引入新第三方库，图标采用内联 SVG 与既有 `src/assets/categories/*.svg`。

---

### 4) 现有功能入口是否齐全无删减 — **通过**

- **全局与导航**：品牌回根页、右上角日期→训练日历弹窗（[App.vue](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/App.vue#L292-L354)）；底栏「今日 / 刷题 / 记录 / 我的」（[AppShell.vue](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/components/AppShell.vue#L1-L11)）。
- **今日与设置**：今日目标与连续打卡、今日推荐与已完成/无候选态、进入详情、调整学习专题与难度（[App.vue](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/App.vue#L397-L461)）、学习概览、完成庆祝弹窗、训练设置页（层级专题与难度 `BottomSheet` + 确认训练，[TrainingSettingsPage.vue](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/pages/TrainingSettingsPage.vue#L1-L134)）。
- **刷题与题库**：分层专题标签、分段难度、随机抽题/重抽、未抽题与无候选态、按分类浏览题库（[PracticePage.vue](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/pages/PracticePage.vue#L1-L145)）；全库搜索、双列大类、二级子专题、难度与平台筛选、分页加载（[ProblemLibrary.vue](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/components/ProblemLibrary.vue#L1-L177)）。
- **记录、详情与表单**：三列统计、四类筛选、去重列表（[ReviewPage.vue](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/pages/ReviewPage.vue#L1-L82)）；题目详情、外链原题、记录/重新训练、历史展开查看/编辑/删除确认弹窗、表单必填项与错因笔记、未保存离开提醒（[App.vue](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/App.vue#L355-L433)、[PracticeForm.vue](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/components/PracticeForm.vue#L1-L92)）。
- **我的、统计与 AI 教练**：当前专题进度摘要（查看全部 / 前往训练设置）、训练档案/AI 教练/专题统计/训练设置 4 项入口、导出 JSON、预览合并导入、清空全部数据确认弹窗（[App.vue](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/App.vue#L489-L570)、[BackupImport.vue](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/components/BackupImport.vue)、[ClearDataDialog.vue](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/components/ClearDataDialog.vue)）、独立专题统计页、AI 教练三板块与跳转题目（[CoachPage.vue](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/pages/CoachPage.vue)）。

---

### 5) 视觉是否达到任务要求 — **部分**

**已达标项**：
- **Apple 健康骨架与安全区**：统一页头 + 32px 大标题 + 20px 圆角卡片分组 + 底部导航；安全区 `env(safe-area-inset-*)` 已覆盖 `.page-shell`、`.tabbar`、`.app-shell`、`.secondary-shell`、[BottomSheet.vue](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/components/BottomSheet.vue#L70) 和 [ConfirmDialog.vue](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/components/ConfirmDialog.vue#L49)。
- **多邻国进度激励**：[StudyActivity.vue](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/components/StudyActivity.vue) 实现了 SVG 进度环（达成变绿）、每日目标表达与连续打卡火焰状态。
- **Notion 配色与字体层级**：主色 `#5941ce` + 中性灰阶 + 语义色（绿/琥珀/红）克制统一，对比度满足可读性，无花哨渐变；大标题 32px / 卡片标题 20px / 正文 16px / 辅助文字 13–14px 层次清晰。
- **触控目标与完整状态**：全局 `button, a, summary` 设 `min-height: 44px; min-width: 44px`，主按钮 52–54px；加载、骨架屏、空态、错误重试、禁用、选中及 `:focus-visible` 均有明确呈现。
- **AI 教练页**：[CoachPage.vue](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/pages/CoachPage.vue) 表单与 54px 主按钮醒目，等待态带旋转指示 + 文案 + 3 块骨架屏；分析/推荐/7 天计划三块卡片以编号 `1/2/3` 分层，每块独立呈现 `AI` / `规则版` 徽标，7 天计划采用墨墨背单词风格的竖向时间线并区分休息日。

**未达标 / 视觉缺陷项**：
1. **题库筛选下拉框 `.smooth-trigger` 缺少边框与阴影**：[style.css](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/style.css#L801-L820) 仅给 `.smooth-trigger` 设置了 `background: white`，受全局 `button { border: 0 }` 影响既无边框也无 `--shadow-1`，在 `--bg: #f6f6fa` 底色上对比极低（约 1.07:1），视觉上边界模糊，与上方带 `1px solid var(--separator)` 的搜索框割裂。
2. **「我的」页 `.list-icon.green` / `.list-icon.orange` 无对应 CSS 规则**：[App.vue](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/App.vue#L513-L545) 模板给图标容器添加了 `green`、`orange` 语义类，但 [style.css](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/style.css#L242-L254) 未定义这两条规则，导致图标全部回退为默认紫色，模板与样式表脱节。
3. **`StudyActivity` 卡片在 320–375px 下存在文案与背景插画碰撞风险**：[style.css](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/style.css#L430-L523) 中 `.algorithm-art` 采用 `position: absolute; right: 4px; width: 31%`（`<=360px` 为 `24%`）。按宽度核算：375px 时左侧 `.goal-ring + gap + .goal-copy(max-width: 44%)` 最远可达 `232.6px`，而插画左边缘位于 `227.15px`；365px 时左侧可达 `238.2px`，插画左边缘在 `231.3px`；320px 时左侧可达 `224.7px`，插画左边缘在 `221px`。当今日练习数达到两位数或系统字号放大时，文字会压到插画左角。
4. **局部间距不统一 / 缺失**：
   - 数据管理卡片（[App.vue](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/App.vue#L555-L566)）本身 `gap: 12px`，叠加 [BackupImport.vue](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/components/BackupImport.vue#L15) 的 `.backup-import { margin-top: 14px }` 与 [style.css](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/style.css#L904) 的 `.data-card .danger-button { margin-top: 12px }`，导致三个纵向操作按钮间距失衡（26px / 24px），且 `BackupImport.vue`、`BottomSheet.vue`、`ConfirmDialog.vue`、`ClearDataDialog.vue` 仍保留多处非 4px 倍数的旧间距（`10px`、`14px`、`17px`、`18px`、`22px`、`23px`、`26px`）。
   - 题目详情的训练历史展开区（[App.vue](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/App.vue#L414-L428)）未设布局间距，各 `<p>` 与 `.ai-placeholder` 紧贴无空隙；[PracticeForm.vue](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/components/PracticeForm.vue#L60-L81) `<details>` 内部 `fieldset` 与「复盘笔记」之间无间距，底部距边框仅 `4px`。
5. **非阻塞视觉细节**：
   - 独立统计页（[LearningStatistics.vue](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/components/LearningStatistics.vue#L39-L51)）仅在一张卡内纵向排布 8 条原生 `<progress>`，与 Keep 风格的数据可视化层次仍有差距（`stats` 已提供总览数据但未做视觉分层）。
   - [ProblemLibrary.vue](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/components/ProblemLibrary.vue#L68-L71) 返回按钮引用深灰静态图 [back.svg](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/assets/categories/back.svg)（`#202B3F`），与紫色按钮文案颜色不统一。
   - [style.css](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/style.css#L1051-L1435) 存在多处 `.coach-*` 重复覆盖声明，以及 [App.vue](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/App.vue#L323) 中未使用的 `.is-secondary` 类名；[ClearDataDialog.vue](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/components/ClearDataDialog.vue#L11) 缺少 `max-height` 与 `overflow: auto`，短屏或横屏时存在裁切风险。

---

### 6) 窄屏是否可能横向溢出 — **通过**

- 全局 `* { box-sizing: border-box; min-width: 0; }` 与 `:root { overflow-wrap: anywhere; }` 有效约束了弹性/网格子项与长标题、长笔记、长题目 ID。
- 横向专题标签 `.topic-chips` 在容器内独立滚动（`overflow-x: auto`），不引发文档级横向溢出；四列分段器、双列网格、三列摘要/操作栏、四列底栏与教练页时间线在 320px 宽度下均有足够空间。
- **临界边界风险**：[TrainingCalendar.vue](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/components/TrainingCalendar.vue#L90-L95) 为 7 列 × `min-width: 44px` = `308px`，目前仅在 `@media (max-width: 340px)` 通过 `margin-inline: -12px` 扩展宽度。在 **341–348px** 视口（`341 - 32 = 309px`，仅余 1px）或存在 `env(safe-area-inset-left/right) > 16px` 的横屏设备上，`.sheet-content` 可能触发内部横向滚动。

---

## 必须修复的问题清单

1. **补齐 `.smooth-trigger` 边界样式**（[style.css](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/style.css#L801-L820)）：为题库难度/来源下拉按钮补充 `border: 1px solid var(--separator)`（或 `box-shadow: var(--shadow-1)`），确保在 `#f6f6fa` 背景下轮廓清晰并与搜索框一致。
2. **修复「我的」页失效图标类**（[App.vue](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/App.vue#L513-L545)、[style.css](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/style.css#L242-L254)）：在 `style.css` 中实现 `.list-icon.green` 与 `.list-icon.orange`（使用既有 `--success-soft`/`--success`、`--warning-soft`/`--warning` 变量），或移除模板中的无效类名。
3. **消除 `StudyActivity` 窄屏文案与插画重叠风险**（[style.css](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/style.css#L430-L523)）：调整 320–375px 下 `.goal-copy` 与 `.algorithm-art` 的占宽/留白，避免两位数题数或 361–374px 区间内文字压到 SVG 插画。
4. **统一数据管理卡、历史详情展开区与 `<details>` 内部间距**（[BackupImport.vue](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/components/BackupImport.vue#L15)、[style.css](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/style.css#L904)、[App.vue](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/App.vue#L414-L428)、[PracticeForm.vue](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/components/PracticeForm.vue#L60-L81)）：去掉 `.backup-import` 的额外 `margin-top: 14px` 统一按 4/8 间距体系排布，为历史展开区和表单 `<details>` 内分组补充合理垂直间隔与底部留白。
5. **放宽 `TrainingCalendar` 窄屏负边距断点**（[TrainingCalendar.vue](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/components/TrainingCalendar.vue#L90-L95)）：将 `@media (max-width: 340px)` 放宽（如 `max-width: 356px`）或适配水平安全区，避免 341px 临界宽度与子像素舍入导致弹窗内横向滚动。
6. **合并前补跑 VCS 越界核验**：执行 `git status --short` 确认 `backend/`、`public/icons/`、`AlgoFlow-爬虫/`、`docs/ai-coach-decision.md` 均未产生任何改动。
