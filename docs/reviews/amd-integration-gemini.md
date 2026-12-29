# AlgoFlow AI 教练接入 AMD Token Factory 代码审查报告

审查基线：[dev-amd-task.md](file:///Users/xiongmengyao/Desktop/AlgoFlow/docs/dev-amd-task.md)、[ai-coach-decision.md](file:///Users/xiongmengyao/Desktop/AlgoFlow/docs/ai-coach-decision.md)、[amd-integration-done.md](file:///Users/xiongmengyao/Desktop/AlgoFlow/docs/dev/amd-integration-done.md) 及 `backend/` 全部源码与测试。

---

## 逐项审查结论

### 1) Key 是否只走环境变量、有无硬编码或日志泄露
**结论：通过**

- **环境变量注入**：密钥仅在 [CoachModel.java](file:///Users/xiongmengyao/Desktop/AlgoFlow/backend/src/main/java/cn/algoflow/coach/CoachModel.java#L32-L39) 通过 `@Value("${RADEON_API_KEY:}")` 读取，未保存在字段中，也未写入 [application.properties](file:///Users/xiongmengyao/Desktop/AlgoFlow/backend/src/main/resources/application.properties#L1-L10)。
- **无硬编码**：`backend/` 源码、配置文件、测试文件（[CoachTest.java](file:///Users/xiongmengyao/Desktop/AlgoFlow/backend/src/test/java/cn/algoflow/coach/CoachTest.java#L91)、[CoachHttpTest.java](file:///Users/xiongmengyao/Desktop/AlgoFlow/backend/src/test/java/cn/algoflow/coach/CoachHttpTest.java#L9)、[CoachModelTest.java](file:///Users/xiongmengyao/Desktop/AlgoFlow/backend/src/test/java/cn/algoflow/coach/CoachModelTest.java#L60)）均未出现 `rc-` 或真实密钥（测试使用空值或随机 UUID）。
- **无日志与响应泄露**：
  - [CoachModel.java](file:///Users/xiongmengyao/Desktop/AlgoFlow/backend/src/main/java/cn/algoflow/coach/CoachModel.java#L41-L49) 显式设置 `logRequests(false)`、`logResponses(false)`，关闭 SDK 请求/响应日志。
  - [CoachModel.java](file:///Users/xiongmengyao/Desktop/AlgoFlow/backend/src/main/java/cn/algoflow/coach/CoachModel.java#L68-L70) 不记录或透传上游异常信息；[application.properties](file:///Users/xiongmengyao/Desktop/AlgoFlow/backend/src/main/resources/application.properties#L5-L6) 保持 `server.error.include-stacktrace=never`、`include-message=never`。
  - [CoachController.java](file:///Users/xiongmengyao/Desktop/AlgoFlow/backend/src/main/java/cn/algoflow/coach/CoachController.java#L10-L12) 的 `/api/health` 仅返回 `status`、`modelConfigured`、`mock` 布尔状态，不暴露 Key 任何信息。

---

### 2) 无 Key / 超时 / 429 / 非法 JSON 是否都降级 `RULE_FALLBACK` 且不抛异常给前端
**结论：通过**

- **无 Key / 强制 Mock**：[CoachModel.java](file:///Users/xiongmengyao/Desktop/AlgoFlow/backend/src/main/java/cn/algoflow/coach/CoachModel.java#L37-L38) 在 `key.isBlank()` 或 `COACH_MOCK=true`（或客户端构建抛 `RuntimeException`）时将 `model` 置空，`generate()` 首行直接返回规则版 `fallback`（`mode="RULE_FALLBACK"`）。
- **超时控制与降级**：[CoachModel.java](file:///Users/xiongmengyao/Desktop/AlgoFlow/backend/src/main/java/cn/algoflow/coach/CoachModel.java#L41-L49) 配置单次 HTTP 超时 25s、`maxRetries(0)`；[generate()](file:///Users/xiongmengyao/Desktop/AlgoFlow/backend/src/main/java/cn/algoflow/coach/CoachModel.java#L57-L81) 额外设定 13s 总截止时间（适配前端 [coachApi.js](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/lib/coachApi.js#L3) 的 15s 超时）和最大 4 并发线程池；超时触发 `TimeoutException`、取消任务并返回 `fallback`。
- **429 / 上游异常 / 线程池满载**：`generate()` 内层捕获所有 `Exception`（最多重试 1 次），外层捕获 `InterruptedException`、`ExecutionException`、`TimeoutException`、`RejectedExecutionException`，均静默降级返回 `RULE_FALLBACK`，不向前端抛出 5xx 异常（请求参数不合法仍由 [ApiErrors.java](file:///Users/xiongmengyao/Desktop/AlgoFlow/backend/src/main/java/cn/algoflow/coach/ApiErrors.java#L1-L17) 正常返回 400）。
- **非法 JSON / 缺字段 / 尾随垃圾 / 重复键**：[CoachModel.java](file:///Users/xiongmengyao/Desktop/AlgoFlow/backend/src/main/java/cn/algoflow/coach/CoachModel.java#L21-L23) 使用独立 `ObjectMapper` 开启 `STRICT_DUPLICATE_DETECTION` 与 `FAIL_ON_TRAILING_TOKENS`（默认 `FAIL_ON_UNKNOWN_PROPERTIES=true`），反序列化失败或字段缺失引发的 `JsonProcessingException` / `NullPointerException` / `IllegalArgumentException` 均在重试 1 次后降级 `RULE_FALLBACK`。

---

### 3) 推荐题与计划题是否校验真实题库 `problemId`
**结论：通过**

- **推荐题（`recommend`）**：[CoachModel.java](file:///Users/xiongmengyao/Desktop/AlgoFlow/backend/src/main/java/cn/algoflow/coach/CoachModel.java#L118-L143) 仅从 `rules.candidates(request)` 前 15 题构建允许集合 `allowed`；模型输出经 `validate()` 逐项校验：数量等于 `count`、`remaining.remove(pick.problemId())`（防越池、防重复、防已完成题被选入）、`catalog.get(pick.problemId()) != null`、`reason` 非空；且最终 `kind`（`NEW`/`REDO`）强制采用 Java 规则值，避免模型篡改或把已完成题标为 `NEW`。任一项失败即丢弃整批、重试 1 次、仍失败降级规则版。
- **7 天计划（`plan`）**：[CoachModel.java](file:///Users/xiongmengyao/Desktop/AlgoFlow/backend/src/main/java/cn/algoflow/coach/CoachModel.java#L145-L173) 以规则计划 `fallback` 的全部任务题号 `ids` 作为允许集合，经 `validate()` 校验全排列、真实题库存在、无重复、`reason` 非空，同时校验每个槽位保持原有优先级层级（未通过 REDO / 待复习 REDO / NEW），`action` 与 `estimatedMinutes` 均由 Java 固定。任一项违规即整份丢弃并降级。
- **薄弱分析（`analysis`）**：[CoachModel.java](file:///Users/xiongmengyao/Desktop/AlgoFlow/backend/src/main/java/cn/algoflow/coach/CoachModel.java#L96-L116) 的 `topicId`、`name`、`evidenceProblemIds`、`sampleSize`、`errorPatterns.type/count` 全部直接复用 Java 统计事实，模型仅生成建议文案，且不发送原始 `note`。

---

### 4) 接口路径与出参结构是否未改
**结论：通过**

- **路径未改**：[CoachController.java](file:///Users/xiongmengyao/Desktop/AlgoFlow/backend/src/main/java/cn/algoflow/coach/CoachController.java#L7-L17) 完整保留 `GET /api/health`、`POST /api/coach/analysis`、`POST /api/coach/recommend`、`POST /api/coach/review-plan`。
- **出参结构与字段未改**：[Models.java](file:///Users/xiongmengyao/Desktop/AlgoFlow/backend/src/main/java/cn/algoflow/coach/Models.java#L1-L30) 与 [ai-coach-decision.md](file:///Users/xiongmengyao/Desktop/AlgoFlow/docs/ai-coach-decision.md#L33-L45) 规格完全一致：
  - `Analysis(mode, weakTopics[{topicId, name, reason, evidenceProblemIds, sampleSize}], errorPatterns[{type, count, advice}], summary)`
  - `Recommendation(mode, items[{problemId, kind, reason}])`
  - `Plan(mode, days[{day, tasks[{problemId, action, reason, estimatedMinutes}]}])`
  - `/api/health`：`{status, modelConfigured, mock}`
  - `Session` 12 字段未增删、`mode` 仍仅取值 `AI` / `RULE_FALLBACK`。

---

### 5) 是否越界改 `src/`、`public/`、`manifest`
**结论：部分**（已读核心文件未见越界改动，但因禁跑命令无法做全仓 `git diff` 证明）

- **已核查文件无越界改动**：
  - [coachApi.js](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/lib/coachApi.js#L1-L64)、[CoachPage.vue](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/pages/CoachPage.vue#L1-L92)、[App.vue](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/App.vue#L1-L363) 仍为原 mock 阶段前端代码（无 AMD / RADEON / 模型相关改动）。
  - [manifest.webmanifest](file:///Users/xiongmengyao/Desktop/AlgoFlow/public/manifest.webmanifest#L1-L17)、[index.html](file:///Users/xiongmengyao/Desktop/AlgoFlow/index.html#L1-L21)、[package.json](file:///Users/xiongmengyao/Desktop/AlgoFlow/package.json#L1-L19)、[vite.config.js](file:///Users/xiongmengyao/Desktop/AlgoFlow/vite.config.js#L1-L7) 保持原样。
  - [.git/HEAD](file:///Users/xiongmengyao/Desktop/AlgoFlow/.git/HEAD) 位于 `codex/amd-coach` 分支，当前改动尚未提交（[.git/refs/heads/codex/amd-coach](file:///Users/xiongmengyao/Desktop/AlgoFlow/.git/refs/heads/codex/amd-coach) 与 [.git/refs/heads/main](file:///Users/xiongmengyao/Desktop/AlgoFlow/.git/refs/heads/main) 指向同一提交 `67d82647`）；[amd-integration-done.md](file:///Users/xiongmengyao/Desktop/AlgoFlow/docs/dev/amd-integration-done.md#L3-L14) 声明仅改动 `backend/` 与该文档。
- **审查范围限制**：因本轮只读审查禁止运行命令，无法执行 `git status --short` / `git diff --stat` 对 `src/`、`public/`、`AlgoFlow-爬虫/` 做 100% 全量工作区核验，需在合并前补跑确认。

---

### 6) 新增依赖坐标与版本是否合理、是否切了镜像源
**结论：通过**

- **依赖坐标与版本**：[build.gradle](file:///Users/xiongmengyao/Desktop/AlgoFlow/backend/build.gradle#L12-L19) 仅新增 `dev.langchain4j:langchain4j-open-ai:1.17.2`，为官方 Maven Central 正式稳定模块，与原有 `dev.langchain4j:langchain4j:1.17.2` 版本严格对齐，适配 Java 17，未引入 beta starter。
- **镜像源与代理**：[build.gradle](file:///Users/xiongmengyao/Desktop/AlgoFlow/backend/build.gradle#L9-L11) 仅配置 `mavenCentral()`，[settings.gradle](file:///Users/xiongmengyao/Desktop/AlgoFlow/backend/settings.gradle#L1-L6) 仅配置 `gradlePluginPortal()` 与 `mavenCentral()`，[gradle.properties](file:///Users/xiongmengyao/Desktop/AlgoFlow/backend/gradle.properties#L1-L6) 保留原 `127.0.0.1:7897` 本机代理，未切换任何国内/阿里云镜像源。

---

### 7) 测试是否覆盖降级与校验、是否真调外部接口
**结论：通过**

- **不真调外部接口**：
  - [CoachHttpTest.java](file:///Users/xiongmengyao/Desktop/AlgoFlow/backend/src/test/java/cn/algoflow/coach/CoachHttpTest.java#L9) 显式固定 `@SpringBootTest(properties = {"RADEON_API_KEY=", "coach.mock=false"})`（优先级高于宿主机环境变量），无外网调用。
  - [CoachModelTest.java](file:///Users/xiongmengyao/Desktop/AlgoFlow/backend/src/test/java/cn/algoflow/coach/CoachModelTest.java#L34-L61) 使用 JDK 内置 `HttpServer` 绑定 `127.0.0.1:0` 本地随机端口模拟 `/v1/chat/completions`，不请求 AMD 接口。
  - [CoachTest.java](file:///Users/xiongmengyao/Desktop/AlgoFlow/backend/src/test/java/cn/algoflow/coach/CoachTest.java#L91) 仅实例化并调用 `health()`，无网络请求。
- **降级与校验覆盖完整**：
  - 无 Key 走 mock 与 `health` 状态：[CoachHttpTest.java](file:///Users/xiongmengyao/Desktop/AlgoFlow/backend/src/test/java/cn/algoflow/coach/CoachHttpTest.java#L13-L36)
  - 强制 `COACH_MOCK=true` 且不发请求：[CoachModelTest.java](file:///Users/xiongmengyao/Desktop/AlgoFlow/backend/src/test/java/cn/algoflow/coach/CoachModelTest.java#L68-L73)
  - 非法 JSON / 尾随垃圾降级：[CoachModelTest.java](file:///Users/xiongmengyao/Desktop/AlgoFlow/backend/src/test/java/cn/algoflow/coach/CoachModelTest.java#L75-L80)
  - 编造 `problemId` 与已完成题拦截：[CoachModelTest.java](file:///Users/xiongmengyao/Desktop/AlgoFlow/backend/src/test/java/cn/algoflow/coach/CoachModelTest.java#L87-L97)
  - 计划题编造 ID 与重复 ID 整份丢弃：[CoachModelTest.java](file:///Users/xiongmengyao/Desktop/AlgoFlow/backend/src/test/java/cn/algoflow/coach/CoachModelTest.java#L140-L149)
  - 429 限流有界重试并降级：[CoachModelTest.java](file:///Users/xiongmengyao/Desktop/AlgoFlow/backend/src/test/java/cn/algoflow/coach/CoachModelTest.java#L107-L110)
  - 上游无响应在 15s 前端超时前降级：[CoachModelTest.java](file:///Users/xiongmengyao/Desktop/AlgoFlow/backend/src/test/java/cn/algoflow/coach/CoachModelTest.java#L99-L105)
  - 重试一次恢复 + 三接口 AI 成功 + 校验 `messages[0].role=system`、`response_format=json_object`、不泄露 `note`：[CoachModelTest.java](file:///Users/xiongmengyao/Desktop/AlgoFlow/backend/src/test/java/cn/algoflow/coach/CoachModelTest.java#L112-L138)

---

## 必须修复的问题清单

**代码必须修复项：无（0 项阻塞缺陷）。**

### 合并前必须补做的非代码确认项
1. **确认工作区无越界改动**：因本次只读审查未运行命令，请在合并前执行 `git status --short` 与 `git diff --stat`，确认变更严格限定在 `backend/` 与 `docs/dev/amd-integration-done.md`，未触碰 `src/`、`public/`、`manifest`、`AlgoFlow-爬虫/`。

### 非阻塞改进建议与实测风险提示（可选）
1. **空白环境变量防护**（[CoachModel.java](file:///Users/xiongmengyao/Desktop/AlgoFlow/backend/src/main/java/cn/algoflow/coach/CoachModel.java#L41-L49)）：若部署环境中显式导出空串 `COACH_BASE_URL=""` 或 `COACH_MODEL=""`，Spring 不会回退冒号默认值；建议在 `client()` 入口显式检查 `url.isBlank() || name.isBlank()` 时返回 `null`，避免意外依赖 SDK 默认地址。
2. **文案 trim 一致性**（[CoachModel.java](file:///Users/xiongmengyao/Desktop/AlgoFlow/backend/src/main/java/cn/algoflow/coach/CoachModel.java#L124-L143)）：`validate()` 调用了 `advice(pick.reason())` 校验非空但未保留 `.strip()` 返回值，`recommend()` 与 `plan()` 输出的 `reason` 仍可能带首尾空白。
3. **真模型联调风险**：13s 总预算对 7 天计划长 JSON 输出及工具多轮调用较紧，且 `CoachModel.JSON` 启用了 `FAIL_ON_UNKNOWN_PROPERTIES=true`（模型多吐一个冗余字段即触发降级）；首次接入真实 `RADEON_API_KEY` 冒烟测试时需重点观察延迟、工具调用与 JSON 兼容表现。
4. **测试补充空间**：[CoachModelTest.java](file:///Users/xiongmengyao/Desktop/AlgoFlow/backend/src/test/java/cn/algoflow/coach/CoachModelTest.java) 可按需补测 `@Tool` 调用轮次及 `plan()` 跨优先级调换（如把 `NEW` 题换进 `REDO` 槽位）的拦截路径。
