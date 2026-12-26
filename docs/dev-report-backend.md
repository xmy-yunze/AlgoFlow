# mock 后端开发报告

日期：2026-12-26。只改动 backend/ 与本报告。已完整阅读决策规格和 README；未改动前端、现有 tests/ 或题库。开始时 main 上已有多项未跟踪文件，均保留。尝试创建 codex/backend-mock 分支，因 .git 写权限受限失败，升级权限请求被拒绝，当前仍在原分支；未提交代码。

## 实现

Spring Boot 3.5.16、Java 17、Gradle Groovy 工程。默认且当前唯一运行模式是规则 mock：所有教练响应 mode=RULE_FALLBACK，health 的 mock/modelConfigured 从配置读取，默认 true/false。没有模型客户端、密钥读取或外部模型请求，笔记不参与规则决策。mock 是随输入变化的确定性结果，不是固定虚构题号。

确定性统计：数组最后一条决定完成状态；不排序日期；legacyCompletedIds 仅对无记录的题兜底（接口的可选兼容扩展）。最新 AC 且掌握不足 80 或非独立完成才待复习；独立 AC 查全历史；掌握度省略时使用 selfRating×20。

分析按末级专题汇总，返回证据题号、训练记录样本数，至少三条记录前明确证据不足；区分反复失败、AC 后依赖辅助/掌握不足、练得少。专题可能重叠，不能相加。错因按每条训练中去重后的类型计数。推荐优先未通过、待复习，再补专题新题，同级按 id 排序；过滤专题和难度后无候选返回空数组，不放宽条件。未通过且有历史记录的题标 REDO，NEW 必定未完成且未练过。

计划固定七天，按相同优先级分配不重复的真实候选；每题分配最多 25 分钟，当天已有任务且余数不足 15 分钟时留空，每天总数不超过预算；候选耗尽后任务为空，不编造题目。规格“先修未通过”指先修复未通过题，已按该优先级实现。

题库启动时读取 ../src/data/problem-catalog.json；CATALOG_PATH 可覆盖，路径相对进程工作目录。未复制题库。topic-names.json 使用 src/data/topics.js 中 id/name 对应关系提取，仅是名称快照；未知名称回退 topicId。更新专题后需要同步名称快照。

## 文件清单

- backend/settings.gradle、build.gradle、.gitignore：构建配置，忽略本地构建产物。
- backend/src/main/resources/application.properties：端口、题库路径、CORS 配置。
- backend/src/main/resources/topic-names.json：来源于现有专题树的名称映射。
- backend/src/main/java/cn/algoflow/coach/CoachApplication.java：启动入口。
- 同目录 Models.java：完整 Session、校验与结构化响应 DTO。
- Catalog.java：启动时只读题库索引与专题名称。
- Statistics.java：确定性统计层。
- CoachService.java：分析、真实候选、七天计划。
- CoachController.java、WebConfiguration.java、ApiErrors.java：四接口、CORS、400 ProblemDetail。
- CoachAiService.java、CoachTools.java：未接线的 AI Service 接口及三个只读 @Tool；工具实例按请求创建，不以单例保存训练档案。
- backend/src/test/java/cn/algoflow/coach/CoachTest.java：五项规则测试，包括完成顺序、待复习、历史独立 AC、缺省掌握度、真实推荐/计划和空样本。
- 同目录 CoachHttpTest.java：health、空数组、未知字段、缺字段/非法 count/坏 JSON 的 HTTP 验证。

## 版本依据与 AI 边界

固定依赖 dev.langchain4j:langchain4j:1.17.2（非 beta）。[Maven Central 版本页](https://central.sonatype.com/artifact/dev.langchain4j/langchain4j/1.17.2) 与[核心版本页](https://central.sonatype.com/artifact/dev.langchain4j/langchain4j-core/1.17.2)可核查；[官方稳定性说明](https://github.com/langchain4j/langchain4j/blob/main/docs/docs/stability-and-versioning.md)说明 langchain4j/core 为稳定模块并以 Java 17 编译。[官方入门](https://docs.langchain4j.dev/get-started/)要求 Java 17+。不引入 beta Spring 集成或 provider starter，避免自动要求密钥；Spring Boot 负责普通 Java 组件，AI Service 仅保留接口。

Spring Boot 3.5.16 使用本机缓存存在的 3.5 系列固定版本，[3.5 官方要求](https://docs.spring.io/spring-boot/3.5/system-requirements.html)对应 Java 17 和 Gradle 8（8.4+）；建议 Gradle 8.14.8。尚未成功解析依赖或编译，因此兼容性最终以本机测试结果为准。

未来真模型的客户端、25 秒超时、最多四轮工具、输出校验与失败重试一次仍未实现；coach.mock 仅描述配置状态，当前没有真模型实现，不得把接口骨架视为真模型已接通。

## 本机启动与测试

本轮 Wrapper 生成和测试都未成功：Gradle 在执行构建前报 Failed to load native library 'libnative-platform.dylib' for Mac OS X aarch64；权限提升请求被拒绝。没有测试通过结论，也没有实际 HTTP 启动联调结论。未创建伪造 Wrapper。请使用已安装的 Java 17 与 Gradle 8.14.8（不要直接使用本机 PATH 中的 Gradle 9）执行：

```bash
cd backend
gradle --version  # 确认 8.14.8，且 JVM 为 17
gradle wrapper --gradle-version 8.14.8
./gradlew test
./gradlew bootRun
```

若未生成 Wrapper，也可 `gradle test`、`gradle bootRun`。第一次需访问 Maven Central 和 Gradle 分发站。默认端口 8080；可设 PORT。换工作目录运行时必须设 CATALOG_PATH 为绝对题库路径；默认路径要求从 backend/ 启动。测试同样从 backend/ 执行，读取仓库中的真实题库，不另存副本。

## 接口示例

下面 Session 可完整用于三个接口；updatedAt 可省略；未知 JSON 属性会忽略。masteryPercent、durationSeconds、errorTypes、note 可省略或为 null；selfRating 必填 1–5，其余标识、日期字符串、结果、来源、完成方式必填。recordedAt/updatedAt 原样接收，不解析排序；前端应继续发送原有 ISO 时间。verdict 支持 AC/WA/TLE/UNFINISHED，assistanceLevel 支持 INDEPENDENT/HINT/SOLUTION。

POST /api/coach/analysis：

```json
{"sessions":[{"id":"demo-1","problemId":"LUOGU:P2249","recordedAt":"2026-12-26T10:00:00+08:00","verdict":"WA","source":"MANUAL","assistanceLevel":"INDEPENDENT","selfRating":2,"masteryPercent":40,"durationSeconds":900,"errorTypes":["边界错误"],"note":"边界检查","updatedAt":"2026-12-26T10:00:00+08:00"}],"limit":3}
```

对应规则响应：

```json
{"mode":"RULE_FALLBACK","weakTopics":[{"topicId":"binary-search","name":"二分","reason":"练得少：证据不足，至少积累 3 次训练后再判断","evidenceProblemIds":["LUOGU:P2249"],"sampleSize":1}],"errorPatterns":[{"type":"边界错误","count":1,"advice":"复盘该类错因，重做引用题并检查边界与复杂度"}],"summary":"证据不足：训练样本少于 3 条；以下仅为规则建议"}
```

POST /api/coach/recommend，可将上述 sessions 原样传入；下面用不存在专题展示无候选契约：

```json
{"sessions":[],"count":1,"topicId":"no-such-topic"}
```

```json
{"mode":"RULE_FALLBACK","items":[]}
```

有候选时 items 元素为 `{"problemId":"LUOGU:P2249","kind":"REDO","reason":"优先修复未通过题"}`（上述 WA 样本过滤 binary-search 时该题排在新题前）。difficulty 使用题库的中文原值，如“基础”；topicId 可用父专题。count 默认 3，范围 1–3；limit 默认 3，范围 1–3。

POST /api/coach/review-plan：

```json
{"sessions":[],"days":7,"minutesPerDay":30,"topicId":"no-such-topic"}
```

```json
{"mode":"RULE_FALLBACK","days":[{"day":1,"tasks":[]},{"day":2,"tasks":[]},{"day":3,"tasks":[]},{"day":4,"tasks":[]},{"day":5,"tasks":[]},{"day":6,"tasks":[]},{"day":7,"tasks":[]}]}
```

移除 topicId 即分配题库候选；任务结构 `{"problemId":"真实题号","action":"NEW 或 REDO","reason":"规则理由","estimatedMinutes":25}`。days 只允许 7；minutesPerDay 必填，范围 1–480。响应示例依代码契约编写，尚非实际运行抓包。

GET /api/health：

```json
{"status":"UP","modelConfigured":false,"mock":true}
```

sessions 必须提供数组（可为空），最多 10000 条；空样本分析明确证据不足，推荐和计划仍可探索真实新题。未知 problemId 记录忽略，analysis summary 提示数量；缺失字段、count 越界、坏 JSON 返回 application/problem+json，包含 status=400 和 detail，不返回堆栈。

## 前端联调注意与剩余风险

- 默认 http://localhost:8080/api；展示 RULE_FALLBACK 标识。未设置鉴权、数据库、云同步、RAG 或聊天。
- 允许 http/https localhost 和 127.0.0.1 任意端口，允许 Content-Type、Accept 请求头。其他域名用 FRONTEND_ORIGINS 逗号分隔精确来源，例如 https://example.com,http://192.168.1.10:5173；不带路径。未启用 Cookie credentials。
- 手机访问需用电脑局域网 IP，并配置手机所用前端来源；HTTPS 页面不能请求 HTTP 后端，部署连通性需要另行验证。
- 所有 sessions 按原数组顺序传入，勿按日期重排。后端不持久化档案，note 不影响规则且不作为指令。
- 当前输出来自同一只读题库索引与过滤管道，确保真实题号；无模型响应重试逻辑，因为没有模型调用。真实模型接入时必须另加输出校验器再上线。
- 尚需在允许 Gradle 执行/联网的环境完成依赖解析、编译、单元与 HTTP 测试，并生成 Wrapper。前端现有测试未运行，本轮未改动前端文件。


## 2026-12-26 修复轮

本轮完成用户清单 1–9，逐条审查对应、实现及测试见 [修复完成记录](dev/backend-fix-done.md)。仅修改 backend/、本报告及明确要求新增的完成记录；未修改 src/ 等前端文件。原有未跟踪文件保持原样，未提交或切换分支。

本轮实际执行缓存 Gradle 8.14.8 的 `gradle test`，退出码 1：`Could not initialize native services / Failed to load native library 'libnative-platform.dylib' for Mac OS X aarch64`。失败发生在编译前。随后申请沙箱外运行被拒绝（approval request failed）。本轮新增测试未执行成功，不能宣称编译、测试或 HTTP 运行通过；未生成 Wrapper。

配置新增 `coach.mock=${COACH_MOCK:true}`、`coach.model-configured=${COACH_MODEL_CONFIGURED:false}`，health 如实返回配置值；后者是显式配置声明，不执行模型探测。即使关闭 mock，也仍返回 RULE_FALLBACK，不调用模型。请求未知题号在三个接口统一过滤；只有 analysis 有 summary 字段，因此过滤提示仅在分析响应中显示。输出仍只从题库候选构造，NEW 排除全部完成题。

上文接口示例仍为未经 HTTP 实测的契约示意：错因建议现在为“补测空集、最小最大值及临界边界，检查下标与条件”；单次 WA 的专题理由现在为“存在未通过题待修复：1 题；证据不足，至少积累 3 次训练后再判断”。每天预算小于 15 分钟时仍允许单个短任务；有任务后不足 15 分钟的余量留空。
