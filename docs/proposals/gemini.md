# AlgoFlow Java 后端 + LangChain4j AI 教练方案

## 1. 总体架构

基于当前现状（Vue 3.5 + Vite 静态 SPA、Hash 导航、Vercel 托管、iPhone Safari PWA 优先、数据仅存 LocalStorage 且题库仅含洛谷/LeetCode 元信息），采用**前端薄改造 + Spring Boot 单体后端 + PostgreSQL + 外部大模型 API**架构。

```mermaid
flowchart LR
    FE["前端 Vue 3.5 SPA (Vercel / iPhone PWA)<br/>本地缓存 + UI + 题库展示"]
    BE["后端 Spring Boot 3 (Java 21)<br/>鉴权 / 档案同步 / 统计聚合 / LangChain4j 编排"]
    DB[("PostgreSQL 16<br/>档案 / 题库快照 / AI 缓存")]
    LLM["外部 LLM API (OpenAI 兼容)<br/>DeepSeek / Qwen / Gemini"]

    FE <-->|"HTTPS JSON + Bearer JWT"| BE
    BE <-->|"JPA / JDBC (SQL 聚合与事务)"| DB
    BE <-->|"LangChain4j AiService + @Tool"| LLM
```

- **前端（Vue 3.5 + Vite，继续部署在 Vercel）**：
  - 保留现有四个 Tab、Hash 路由、浅紫 UI 2.0 和本地题库浏览体验；LocalStorage 从“唯一数据源”降级为“登录态下的本地读缓存 + 未登录离线模式”。
  - 新增统一 `apiClient`（携带 `Authorization: Bearer <token>`）、云端迁移弹窗，以及 AI 诊断/推荐/复习计划视图（直接接管详情页与训练历史中已预留的 AI 占位区）。
- **后端（Spring Boot 3 + Java 21 + LangChain4j）**：
  - 承载用户鉴权、训练档案 CRUD、备份 JSON 幂等导入、题库元信息同步。
  - 承载**确定性统计与规则层**（与前端 `practice.js` / `trainingLog.js` 保持同一口径）以及 **LangChain4j AI 编排层**（Prompt 管理、受控 Tool Calling、结构化输出校验、限流与缓存）。
- **数据库（PostgreSQL 16）**：
  - 存用户、训练记录、旧版完成标记、训练偏好、题库/专题只读快照，以及 AI 诊断与复习计划缓存。
- **大模型（外部托管 OpenAI 兼容 API）**：
  - 仅由后端调用，API Key 不下发前端；通过 LangChain4j 屏蔽厂商差异，支持按成本和 JSON 稳定性随时切换模型。
- **核心数据流**：
  1. **档案同步流**：用户在 iPhone 新增/编辑/删除训练记录 → 调后端写 PostgreSQL 并推进 `archive_version` → 返回最新结果并更新 LocalStorage；换设备打开时拉取云端快照覆盖本地缓存。
  2. **迁移流**：前端直接读取 `algoflow:v1:learning` 与 `algoflow:v1:training-choice`，组装为现有 `schemaVersion: 1` JSON 提交到导入接口，先预览合并结果再确认入库。
  3. **AI 教练流**：用户触发分析/推荐/排期 → 后端先按 `archive_version` 查缓存 → 未命中时由 LangChain4j `AiService` 调用只读 `@Tool` 查询 SQL 聚合结果与候选题目 → 后端校验模型输出的 `problemId` 合法性并落库缓存 → 返回结构化 JSON 供前端渲染。

---

## 2. 第一版范围

### 只做 3 件事
1. **训练档案上云与本地一键迁移**：提供轻量账号登录、训练记录云端读写与多端拉取，支持直接将现有 `schemaVersion: 1` 本地档案安全合并到云端，解决 iPhone 与电脑数据隔离问题。
2. **训练档案诊断与错因/薄弱专题分析**：基于真实训练记录（`verdict`、`assistanceLevel`、`masteryPercent`、`errorTypes`、`durationSeconds`、`note`），输出薄弱专题排序、高频错因画像与单题复盘分析，替换训练历史中的「AI 复盘分析」占位区。
3. **AI 推荐下一题 + 7 天可执行复习计划**：综合薄弱专题、待复习题（已 AC 但掌握 < 80% 或非独立完成）与未完成题库，推荐下一题（附理由并可直达题目详情），并生成未来 7 天每日 1～2 题的复习/补强计划。

### 明确不做什么
- **不做多轮自由聊天型「AI 解题教练」**：当前题库没有题面正文与样例，自由聊解题思路极易幻觉、消耗大量 Token，详情页的「AI 解题教练」留到第二版。
- **不做 OJ 爬虫、题面抓取与自动判题同步**：继续保持「手动自报、原题外链跳转」边界，规避反爬与版权问题。
- **不做向量库与 RAG**：第一版无长文档语料，不引入 pgvector / Milvus / Embedding 流水线。
- **不做复杂离线双向同步（CRDT / WebSocket / 离线写队列）**：登录态以云端为唯一真源，弱网写失败提示重试，不做双端离线合并引擎。
- **不做社交、排行榜、计费或复杂权限系统**：面向个人及极少量测试用户，仅做单用户每日 AI 调用配额。

---

## 3. 接口设计

统一前缀 `/api/v1`，除登录/注册外均通过 `Authorization: Bearer <jwt>` 鉴权；错误统一返回 `{ code, message, requestId }`。

| 分组 | 方法与路径 | 核心入参 | 核心出参 |
| --- | --- | --- | --- |
| 鉴权 | `POST /api/v1/auth/register`<br>`POST /api/v1/auth/login` | `{ email, password }` | `{ accessToken, expiresIn, user: { id, email } }` |
| 档案快照 | `GET /api/v1/archive/snapshot` | Query: `since?`（ISO 时间，可选增量） | `{ archiveVersion, serverTime, settings, trainingChoice, legacyCompletedIds, sessions: [...] }` |
| 训练记录 | `POST /api/v1/sessions` | `{ id, problemId, recordedAt, verdict, assistanceLevel, selfRating, masteryPercent, durationSeconds, errorTypes, note }` | `201` `{ session, completedIds, archiveVersion }`（客户端传 UUID `id` 保证重试幂等） |
| 训练记录 | `PUT /api/v1/sessions/{id}`<br>`DELETE /api/v1/sessions/{id}` | `PUT`: 同新增可变字段（不含 `problemId`）<br>`DELETE`: 无 Body | `PUT`: `{ session, completedIds, archiveVersion }`<br>`DELETE`: `{ deletedId, completedIds, archiveVersion }` |
| 训练设置 | `PUT /api/v1/preferences` | `{ settings: { topicId, difficulty }, trainingChoice }` | `{ archiveVersion, updatedAt }` |
| 本地迁移 | `POST /api/v1/archive/import` | `{ dryRun: true\|false, schemaVersion: 1, learning, trainingChoice }`（直接复用现有备份 JSON） | `{ dryRun, total, added, duplicates, conflicts: [sessionId], legacyAdded, unknownProblemIds: [], archiveVersion }` |
| AI 诊断 | `POST /api/v1/coach/diagnosis` | `{ windowDays: 30, forceRefresh: false }` | `{ cached, generatedAt, summary, weakTopics: [{ topicId, topicName, reason, masteryAvg, failRate }], errorPatterns: [{ errorType, count, insight, problemIds }], actionItems: [...] }` |
| 单题复盘 | `POST /api/v1/coach/sessions/{id}/review` | `{ forceRefresh: false }` | `{ cached, rootCause, missedCheckpoints: [...], nextStep }`（用于替换记录详情「AI 复盘分析」） |
| AI 推题 | `POST /api/v1/coach/next-problem` | `{ mode: "WEAKNESS"\|"REVIEW"\|"BALANCED", topicId?, difficulty?, excludeProblemIds?: [] }` | `{ problemId, title, platform, difficulty, leafTopicIds, recommendType: "NEW"\|"REDO", reason, focusHint, alternatives: [problemId] }` |
| 复习计划 | `POST /api/v1/coach/review-plan`<br>`GET /api/v1/coach/review-plan/latest` | `POST`: `{ days: 7, dailyTarget: 2, focusTopicId?, forceRefresh: false }` | `{ planId, cached, startDate, endDate, goal, items: [{ dayIndex, date, problemId, taskType: "FIX_WRONG"\|"REVIEW_OLD"\|"NEW_PRACTICE", reason, estimatedMinutes, targetMastery }] }` |

---

## 4. 数据模型

### 上云需建的 7 张表（PostgreSQL）

1. **`users`**：`id (UUID PK)`、`email (UNIQUE)`、`password_hash`、`daily_ai_quota (INT)`、`created_at`
2. **`topic_taxonomy`**（由 `src/data/topics.js` 同步生成的只读元数据表）：`id (VARCHAR PK)`、`name`、`parent_id`、`ancestor_ids (TEXT[])`、`depth (SMALLINT)`
3. **`problem_catalog`**（由 `src/data/problem-catalog.json` 同步生成的只读元数据表）：`id (VARCHAR PK, 如 LUOGU:P2249)`、`platform`、`external_id`、`title`、`difficulty`、`leaf_topic_ids (TEXT[])`、`topic_ids (TEXT[])`、`focus`、`url`、`catalog_version`
4. **`training_sessions`**（核心档案表，字段与前端 `Session` 1:1 对齐）：
   - `id (VARCHAR(200) PK)`（沿用前端 `crypto.randomUUID()`）、`user_id (UUID FK)`、`problem_id (VARCHAR FK -> problem_catalog.id)`
   - `recorded_at (TIMESTAMPTZ)`、`updated_at (TIMESTAMPTZ)`、`deleted_at (TIMESTAMPTZ NULL)`
   - `verdict (VARCHAR: AC/WA/TLE/UNFINISHED)`、`source (VARCHAR DEFAULT 'MANUAL')`、`assistance_level (VARCHAR: INDEPENDENT/HINT/SOLUTION)`
   - `self_rating (SMALLINT 1..5)`、`mastery_percent (SMALLINT 0..100)`、`duration_seconds (INT NULL)`
   - `error_types (TEXT[])`、`note (TEXT)`
   - 索引：`(user_id, recorded_at DESC)`、`(user_id, problem_id, recorded_at DESC)`（支撑按题取最新记录）。
5. **`user_legacy_completions`**（兼容早期无训练记录的手动完成标记 `legacyCompletedIds`）：`user_id (UUID)`、`problem_id (VARCHAR FK)`、`created_at`，联合主键 `(user_id, problem_id)`。
6. **`user_preferences`**：`user_id (UUID PK)`、`topic_id`、`difficulty`、`training_choice_json (JSONB)`、`archive_version (BIGINT DEFAULT 0)`、`updated_at`。每次记录或偏好变更，`archive_version` 原子 `+1`，用于失效 AI 缓存。
7. **`coach_artifacts`**（缓存 AI 诊断、单题复盘、复习计划并记录成本）：`id (UUID PK)`、`user_id (UUID)`、`artifact_type (DIAGNOSIS/SESSION_REVIEW/REVIEW_PLAN)`、`ref_id (VARCHAR NULL, 如 sessionId)`、`archive_version (BIGINT)`、`payload_json (JSONB)`、`model_name`、`prompt_tokens`、`completion_tokens`、`created_at`。

### 本地数据迁移方案
- **触发时机**：用户首次在设备上登录，前端检测到 LocalStorage 中 `algoflow:v1:learning` 存在 `sessions` 或 `legacyCompletedIds` 时，弹出“检测到本机训练档案，是否同步到云端”引导（同时在「我的 → 数据管理」保留手动导入入口）。
- **两阶段安全合并（完全沿用现有 `backupImport.js` 心智）**：
  1. **预览校验**：前端把本地 `learning` 与 `trainingChoice` 组装为 `schemaVersion: 1` JSON，发送 `POST /api/v1/archive/import`（`dryRun: true`）。后端校验字段范围、验证所有 `problemId` 存在于 `problem_catalog`，并按 `session.id` 分类为：新增、完全一致跳过、同 ID 内容冲突。
  2. **确认落库**：前端展示“新增 X 条 / 重复跳过 Y 条 / 冲突 Z 条”，用户确认后以 `dryRun: false` 事务提交；同 ID 冲突默认**保留云端已有记录**（避免旧设备覆盖新修改），合并完成后前端用 `GET /api/v1/archive/snapshot` 回写本地缓存。
  3. **回退兜底**：保留现有本地 JSON 导出按钮，不删除本地备份能力；`algoflow:celebration-day` 等纯 UI 一次性状态继续留本地，不上云。

---

## 5. LangChain4j 用法

### AI Service 声明方式
按场景拆分为 3 个无状态、强类型输出的声明式 `AiService`（不用多轮 `ChatMemory`），返回值直接映射为 Java `record`（Structured Outputs），减少解析脆弱性：

- **`DiagnosisCoachService`**：`DiagnosisReport diagnose(@UserMessage String request)`，系统提示词限定“仅依据工具返回的手动自报训练档案分析，区分练习覆盖率与真实掌握度，不编造题号和判题数据”。
- **`NextProblemCoachService`**：`NextProblemAdvice recommend(@UserMessage String request)`，要求必须从工具返回的候选题目 ID 中选择主推题与备选题，明确标注 `NEW` 或 `REDO`。
- **`ReviewPlanCoachService`**：`ReviewPlanDraft buildPlan(@UserMessage String request)`，要求按“先修未通过/高错因旧题 → 再巩固待复习 AC 题 → 适量补薄弱专题新题”的节奏编排 7 天计划。

**关键安全约束**：绝不把 `userId` 作为 `@Tool` 参数交给模型生成；由 Spring 请求上下文/每次请求创建的带 `userId` 的 Tool 对象在服务端绑定当前用户，彻底杜绝越权或模型传错用户 ID。

### 给模型的 `@Tool` 工具方法（全部只读、SQL 先聚合）
原则：**算术、去重、筛选、完成状态计算全在 Java + SQL 完成，模型只做模式归纳、优先级权衡和建议生成。**

1. `getTopicPerformanceSummary(int windowDays)`：返回各算法大类及已练末级专题的统计（题库总数、已练题数、最新 AC 数、独立 AC 数、平均 `masteryPercent`、待复习题数、最近训练日期）。
2. `getErrorPatternSummary(int windowDays)`：统计 5 类 `errorTypes` 的出现次数、高频关联专题，并附每种错因最近 3 条代表性复盘笔记摘录（单条截断 ≤ 200 字，防止单条万字笔记撑爆上下文）。
3. `getPendingAndReviewProblems(int limit)`：按现有规则返回「待解决（最新非 AC）」与「待复习（最新 AC 且 `masteryPercent < 80` 或 `assistanceLevel != INDEPENDENT`）」的题目列表（上限 20 条，含 `problemId`、标题、专题、最新结果、掌握度、错因、距上次练习天数）。
4. `listCandidateNewProblems(String topicId, String difficulty, int limit)`：从 `problem_catalog` 过滤掉当前用户 `completedIds` 后返回候选新题（上限 15 条，含 `problemId`、标题、难度、末级专题、`focus`）。
5. `getProblemSessionHistory(String problemId)`：返回某道题的历次训练记录明细，供单题「AI 复盘分析」使用。

### RAG 用不用
**第一版明确不用 RAG（不引入向量库和 Embedding）。**
- **数据强结构化**：训练档案与专题树天然适合 SQL 精确聚合与条件过滤（例如“找待复习的二分题”），SQL 100% 准确，向量相似度反而容易漏召回或混入无关题。
- **语料体量小且无长文档**：题库只有元信息（不含题面与题解），个人训练记录经工具聚合后输入仅 1k～3k tokens，直接放进上下文成本极低、延迟更短。
- **演进路径**：仅当后续版本引入“个人长篇题解/算法模板笔记库”需要跨文章语义检索时，再在现有 PostgreSQL 上启用 `pgvector`，无需推翻现有架构。

---

## 6. 风险与坑

1. **坑 1：LLM 编造不存在的 `problemId`、推荐已完成题，或输出不合法 JSON 导致接口报错**
   - **怎么避**：候选池收口，要求模型只能从工具返回的 ID 中挑选；后端增加硬性后置校验（验证每个 `problemId` 存在于 `problem_catalog`，且 `NEW` 类型不在 `completedIds` 中），校验失败自动重试 1 次，仍失败则无缝降级到确定性规则引擎（待复习优先 + 现有 `candidates()` 随机兜底）。模型配置优先用 `json_object` + 明确 Schema 提示 + Jackson 校验，不强依赖单一厂商的 strict `json_schema`。
2. **坑 2：iPhone Safari PWA 跨站鉴权掉登录 + AI 慢请求触发断连或重复扣费**
   - **怎么避**：Vercel 前端与独立后端域之间**不用跨站 Cookie**（易被 Safari ITP 拦截），改用 `Authorization: Bearer <JWT>`，或通过同主域子路径反向代理 `/api/*`。对 AI 接口限制最大 Tool 调用轮次（≤ 4 轮）和单次超时（25s），前端点击后立即禁用按钮并展示明确加载态；后端对同一用户加并发锁、每日调用配额，并按 `archive_version` 缓存诊断与计划结果，避免重复点击烧 Token。
3. **坑 3：前后端题库版本脱节、统计口径不一致导致“两端看到的状态打架”**
   - **怎么避**：以仓库里的 `problem-catalog.json` 和 `topics.js` 为唯一真源，提供一键同步脚本/启动任务导入 PostgreSQL，题库变更先发后端再发前端，避免导入或同步时触发外键报错。后端严格复现前端既有规则（最新一条 `recordedAt` 决定完成状态、兼容 `legacyCompletedIds`、待复习判定公式一致、`deleted_at` 软删除），并把现有规则测试的核心用例在后端用 JUnit 复写一份回归测试。

---

## 7. 工作量估计

按 **1 名熟悉 Spring Boot 与基础前端的开发者、业余每周投入 10～12 小时**估算，第一版从零到 iPhone 真机可用约需 **4～5 周（45～55 小时）**：

| 阶段 | 时间 | 主要交付物 |
| --- | --- | --- |
| 第 1 周 | 10～12h | Spring Boot 3 骨架、PostgreSQL + Flyway 7 张表、`problem-catalog.json` / `topics.js` 导入脚本、JWT 登录鉴权 |
| 第 2 周 | 12～14h | `sessions` CRUD、`preferences`、快照接口、`archive/import`（含 `dryRun` 预览合并）、前端同步适配层与迁移弹窗、规则一致性单测 |
| 第 3 周 | 12～15h | LangChain4j 集成、5 个只读 `@Tool` 方法、诊断/单题复盘/推题/7 天计划 `AiService`、Prompt 调优、后置校验兜底与 `coach_artifacts` 缓存 |
| 第 4 周 | 10～12h | 前端接入 AI 诊断/推题/复习计划 UI（沿用浅紫 UI 2.0）、替换「AI 复盘分析」占位区、服务端部署与配额限流、iPhone Safari 主屏幕真机验收 |
| 缓冲 | 0.5～1 周 | 不同模型 JSON 输出稳定性打磨、真实训练数据下的 Prompt 质量微调、弱网与异常处理补齐 |
