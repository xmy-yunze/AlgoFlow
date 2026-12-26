# AlgoFlow 前端轮只读审查报告（AI 教练页）

## 一、审查结论

- **总体结论**：**有条件通过（无 P0 阻塞项，需修复 P1 项后合并/进入实机验收）**。
- **核心契约与红线**：请求体 12 字段、响应结构、笔记截断与不发送开关、防重复提交与重试、`RULE_FALLBACK` 规则版明示、空档案空状态均与后端契约及任务要求基本一致；**零越界改动**（未改 `localStorage` 结构、`schemaVersion:1` 备份格式、`backend/`、现有推荐/记录/统计逻辑或依赖，未含密钥）。
- **既有测试复核**：本轮只读执行 `npm test` 通过 **36/36**（与 [frontend-done.md](file:///Users/xiongmengyao/Desktop/AlgoFlow/docs/dev/frontend-done.md#L25-L27) 一致）；但尚未新增 `coachApi.js` 单测，且未启动后端联调与真机/浏览器视觉验收。
- **主要缺陷**：`CoachPage.vue` 复用了定义在 `App.vue` `<style scoped>` 内的 `.library-return`，导致返回按钮实际无样式且被拉伸（P1）；已拍板规格中“推荐题可一键进入题目详情”未实现（P1）。

---

## 二、逐条核对

### 1. 请求体字段与后端契约一致性
- **核对结果**：**基本一致（存在 2 处边缘健壮性缺口）**
- **依据**：
  - [coachApi.js](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/lib/coachApi.js#L25-L47) 封装了 `GET /api/health`、`POST /api/coach/analysis`、`/api/coach/recommend`、`/api/coach/review-plan`，超时 15 秒，错误转中文并透传 `ProblemDetail.detail`。
  - `toCoachSession` 完整组装后端 [Models.java](file:///Users/xiongmengyao/Desktop/AlgoFlow/backend/src/main/java/cn/algoflow/coach/Models.java#L8-L19) 要求的全部 12 字段：`id`、`problemId`、`recordedAt`、`verdict`、`source`、`assistanceLevel`、`selfRating`、`masteryPercent`（缺省 `null`）、`durationSeconds`（缺省 `null`）、`errorTypes`（缺省 `[]`）、`note`、`updatedAt`（有值才发）。
  - `buildCoachPayload` 按原数组顺序映射 `sessions`（不按 `recordedAt` 重排），携带 `legacyCompletedIds`（`state?.legacyCompletedIds ?? state?.completedIds ?? []`），且只构造副本不修改原始 `state`。
  - `recommend` 传 `count: 3`，`reviewPlan` 传 `days: 7` 与 `minutesPerDay`（前端校验 1–480），与 [Models.java](file:///Users/xiongmengyao/Desktop/AlgoFlow/backend/src/main/java/cn/algoflow/coach/Models.java#L16-L19) 及 [CoachService.java](file:///Users/xiongmengyao/Desktop/AlgoFlow/backend/src/main/java/cn/algoflow/coach/CoachService.java#L78-L90) 匹配。
- **缺口**：
  - [coachApi.js](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/lib/coachApi.js#L2-L11) 仅去掉 `BASE` 尾斜杠再拼 `/api${path}`；而 [dev-report-backend.md](file:///Users/xiongmengyao/Desktop/AlgoFlow/docs/dev-report-backend.md#L105) 写着“默认 `http://localhost:8080/api`”，若用户将 `VITE_COACH_API_BASE` 配成带 `/api` 的地址，会拼成 `/api/api/...` 导致 404。
  - 后端 `Models.Session` 对 `errorTypes` 施加了 `List<@NotBlank String>` 校验，但 [backupImport.js](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/lib/backupImport.js#L15) 未禁止空字符串项，`toCoachSession` 直接透传未过滤空白字符串，极端导入数据下可能触发后端 400。

### 2. 笔记截断与“不发送笔记”开关
- **核对结果**：**通过（有 1 处字符截断细节可优化）**
- **依据**：
  - [coachApi.js](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/lib/coachApi.js#L4) 定义 `NOTE_LIMIT = 200`，[coachApi.js](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/lib/coachApi.js#L31) 在 `sendNotes` 为 `true` 时截断 200 字，为 `false` 时置为 `''`，不修改原始 `state.sessions`。
  - [CoachPage.vue](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/pages/CoachPage.vue#L9) 默认 `sendNotes = ref(true)`，[CoachPage.vue](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/pages/CoachPage.vue#L39) 用 Vue 3 复选框 `:true-value="false" :false-value="true"` 实现“默认未勾选=发送（限 200 字），勾选‘不发送笔记’=`sendNotes` 变 `false`→`note` 置空”，语义与行为自洽。
- **细节**：`s.note.slice(0, NOTE_LIMIT)` 按 UTF-16 码元截断，第 200 位为 emoji 代理对时会切出孤立半字符，可改用 `Array.from`。

### 3. 防重复提交、Loading 与错误重试
- **核对结果**：**通过（含少量交互与真模型前瞻项）**
- **依据**：
  - [CoachPage.vue](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/pages/CoachPage.vue#L19-L30) 函数入口有 `if (loading.value) return`，模板中“一键生成”与“重试”按钮均绑定 `:disabled="loading"`，文案切换为 `生成中…`。
  - 使用 `Promise.all` 并行调用三接口；任一失败在 `role="alert"` 区域显示中文错误信息与“重试”按钮；`finally` 保证 `loading` 复位。
- **细节**：
  - 校验失败（如分钟数越界）也会在 `.coach-error` 渲染“重试”按钮，此时直接点击只会重复校验失败。
  - 二次生成失败时旧 `result` 仍显示在错误框下方且无过期提示；离开页面卸载 `CoachPage` 时未中止在途 `fetch`。
  - 当前 15 秒超时符合 [dev-frontend-task.md](file:///Users/xiongmengyao/Desktop/AlgoFlow/docs/dev-frontend-task.md#L6)，但 [ai-coach-decision.md](file:///Users/xiongmengyao/Desktop/AlgoFlow/docs/ai-coach-decision.md#L30) 约定真模型单次超时 25 秒（含工具轮次与重试），后续接入真模型前须同步放宽前端超时。

### 4. `mode=RULE_FALLBACK` 是否明示规则版
- **核对结果**：**mock 轮通过（混合降级场景可增强）**
- **依据**：
  - [CoachPage.vue](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/pages/CoachPage.vue#L16-L17) 检查三接口响应的 `mode === 'RULE_FALLBACK'`，命中时在结果区顶部渲染醒目琥珀色提示条（[CoachPage.vue](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/pages/CoachPage.vue#L44)）：“规则版（mock，未接真模型）· 以下为确定性规则结果，非 AI 分析”，没有冒充 AI。
- **细节**：若未来真模型阶段三接口中仅某一个降级为 `RULE_FALLBACK`，顶部全局横幅会误将未降级的 AI 卡片一并标成“规则版（mock）”，后续宜补充卡片级 `mode` 标记。

### 5. 空档案 / 样本不足空状态与页面展示
- **核对结果**：**空状态通过；页面展示存在 2 项明显问题**
- **依据**：
  - 空档案（`sessions` 为 `undefined` 或 `[]`）时，[CoachPage.vue](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/pages/CoachPage.vue#L36) 显示友好引导提示，不报错不白屏，且仍可点击生成探索性新题推荐。
  - `weakTopics`、`errorPatterns`、`items` 及 7 天计划空日均有明确空态文案（[CoachPage.vue](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/pages/CoachPage.vue#L48-L70)）；弱项 Top3、证据题、错因、推荐题 `NEW`/`REDO`、7 天计划分钟数及当天合计均已展示。
- **问题**：
  1. **返回按钮样式失效（视觉缺陷）**：[CoachPage.vue](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/pages/CoachPage.vue#L34) 使用 `<button class="library-return">`，但 `.library-return` 仅定义在 [App.vue](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/App.vue#L349) 的 `<style scoped>` 中，Vue 作用域样式不会匹配子组件内部元素；又因 `.coach-page` 为 `display: grid`，该按钮会呈现浏览器默认灰色样式并横向拉满整行。
  2. **缺少“推荐题一键进入题目详情”**：[ai-coach-decision.md](file:///Users/xiongmengyao/Desktop/AlgoFlow/docs/ai-coach-decision.md#L8) 明确要求推荐下一题“可一键进入题目详情”，当前 [CoachPage.vue](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/pages/CoachPage.vue#L58-L62) 与 [App.vue](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/App.vue#L338) 未接入点击跳转。
  3. 7 天计划中 `d.tasks.reduce` / `d.tasks.length`（[CoachPage.vue](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/pages/CoachPage.vue#L66-L67)）未对 `d.tasks` 判空；且查到题目标题时未同时展示 `problemId`。

### 6. 是否越界修改现有逻辑 / `localStorage` / 备份格式 / `backend/`
- **核对结果**：**完全合规，无越界**
- **依据**：
  - `git diff --name-only` 仅含 [src/App.vue](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/App.vue)（+7/-3 行）与 [src/style.css](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/style.css)（+11 行，全为 `.coach-*` 新增规则）。
  - 新增文件仅为 [src/lib/coachApi.js](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/lib/coachApi.js)、[src/pages/CoachPage.vue](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/pages/CoachPage.vue) 与 [docs/dev/frontend-done.md](file:///Users/xiongmengyao/Desktop/AlgoFlow/docs/dev/frontend-done.md)。
  - [package.json](file:///Users/xiongmengyao/Desktop/AlgoFlow/package.json)、[recommendations.js](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/lib/recommendations.js)、[practice.js](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/lib/practice.js)、[backupImport.js](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/lib/backupImport.js)、`backend/` 及 `tests/` 均未改动；无新增依赖、无密钥、无写 `localStorage` 逻辑。
  - [frontend-done.md](file:///Users/xiongmengyao/Desktop/AlgoFlow/docs/dev/frontend-done.md) 如实记录了未启动后端联调、未做真机/浏览器检查与未测 CORS，无虚报。

---

## 三、必须再修清单（P0 / P1 / P2）

### P0（阻塞上线 / 违反红线）
- **无**。

### P1（合并/联调验收前必须修复）
1. **修复 `CoachPage.vue` 返回按钮样式失效**
   - 位置：[CoachPage.vue](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/pages/CoachPage.vue#L34)、[App.vue](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/App.vue#L349)、[style.css](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/style.css#L165)
   - 修复：在 `src/style.css` 新增 `.coach-back`（或将 `.library-return` 样式补到 `.coach-page .library-return`），设置 `justify-self: start; min-height: 44px; padding: 0; border: 0; background: transparent; color: #202B3F; font-size: 14px;`。
2. **补齐“推荐题一键进入题目详情”（对齐已拍板规格）**
   - 位置：[CoachPage.vue](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/pages/CoachPage.vue#L5-L6)、[CoachPage.vue](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/pages/CoachPage.vue#L58-L62)、[App.vue](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/App.vue#L261-L268)、[App.vue](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/App.vue#L338)
   - 修复：若推荐题在本地 `problems` 中存在，支持点击触发 `@open` 进入题目详情页，并在 `App.vue` 处理 `source === 'coach'` 的展示文案与返回 `#/profile/coach`（不动现有其他来源逻辑）。
3. **补充 `coachApi.js` 单元测试并完成一次真实联调 + 移动端目视验收**
   - 位置：[coachApi.js](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/lib/coachApi.js#L1-L47)、`tests/`
   - 修复：用既有 `node --test` 补充单测覆盖 12 字段映射、200 字截断、`sendNotes=false` 置空、不修改原 `state`、`legacyCompletedIds` 兜底、超时与非 2xx `ProblemDetail` 错误解析；待后端可执行后完成 `bootRun` + Vite dev 实测（含 CORS 与 iPhone 窄屏布局）。

### P2（健壮性与交互打磨）
1. **规范 `VITE_COACH_API_BASE` 拼接与错误提示地址**：[coachApi.js](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/lib/coachApi.js#L2-L17) 兼容末尾带 `/api` 的配置（剥离尾部 `/api`），连接失败提示中展示实际 `${BASE}` 而非写死 `http://localhost:8080`。
2. **输入与载荷边界防御**：
   - [coachApi.js](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/lib/coachApi.js#L30-L31)：`errorTypes` 过滤非字符串/空白串，避免触发后端 `@NotBlank` 400；笔记截断改用 `Array.from(s.note).slice(0, NOTE_LIMIT).join('')` 避免切裂 emoji。
   - [CoachPage.vue](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/pages/CoachPage.vue#L21-L22)：小数分钟数做整数归一化或报错；区分输入校验错误与请求失败（校验错误不显示“重试”按钮）。
3. **响应防御与展示细节**：
   - [CoachPage.vue](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/pages/CoachPage.vue#L66-L67)：对 `d.tasks` 使用 `(d.tasks ?? [])` 判空；7 天计划任务项同时展示 `problemId`，与推荐题/证据题保持一致。
   - [CoachPage.vue](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/pages/CoachPage.vue#L16-L44)：未来接真模型前，为三张卡片分别标注 `mode`（避免部分降级时误标），并将前端超时与后端 25 秒超时策略对齐。
4. **移动端样式与生命周期微调**：
   - [style.css](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/style.css#L166-L168)：`.coach-toggle` 增加 `min-height: 44px`、`.coach-toggle input` 增加 `flex-shrink: 0`；消除 `.coach-error .secondary-button` 叠加 `margin-top` 的多余留白。
   - [CoachPage.vue](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/pages/CoachPage.vue#L19-L30)：卸载时中止在途请求；二次生成失败时提示下方结果来自上次生成。
   - [App.vue](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/App.vue#L285)：`watch` 监听列表可顺带纳入 `coachOpen` 以在路由切换时收起训练日历弹窗。
