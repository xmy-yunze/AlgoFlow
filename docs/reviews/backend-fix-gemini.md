# 后端修复轮复审报告

复审范围：[dev-backend-fix-task.md](file:///Users/xiongmengyao/Desktop/AlgoFlow/docs/dev-backend-fix-task.md)（清单 1–9）、[ai-coach-decision.md](file:///Users/xiongmengyao/Desktop/AlgoFlow/docs/ai-coach-decision.md)、[dev-report-backend.md](file:///Users/xiongmengyao/Desktop/AlgoFlow/docs/dev-report-backend.md)、[backend-fix-done.md](file:///Users/xiongmengyao/Desktop/AlgoFlow/docs/dev/backend-fix-done.md) 及 `backend/` 全部 17 个文件（只读静态复审，未执行构建或 git 命令）。

---

## 一、修复清单 1–9 逐条核对

| 清单 | 要求摘要 | 结论 | 核心核对依据 |
|---|---|---|---|
| 1 | `legacyCompletedIds` 含 `null` 不 500；未知 id 过滤并在 `summary` 提示，不污染 `completed` | **已修** | [CoachService.java](file:///Users/xiongmengyao/Desktop/AlgoFlow/backend/src/main/java/cn/algoflow/coach/CoachService.java#L9-L18)、[Statistics.java](file:///Users/xiongmengyao/Desktop/AlgoFlow/backend/src/main/java/cn/algoflow/coach/Statistics.java#L12) |
| 2 | 入参未知 `problemId` 不整请求 400，忽略并在 `summary` 提示；出参校验保持 | **已修** | [CoachService.java](file:///Users/xiongmengyao/Desktop/AlgoFlow/backend/src/main/java/cn/algoflow/coach/CoachService.java#L9-L41)、[CoachTools.java](file:///Users/xiongmengyao/Desktop/AlgoFlow/backend/src/main/java/cn/algoflow/coach/CoachTools.java#L13-L15) |
| 3 | `topicId` / `difficulty` 空字符串 `""` 按未筛选处理 | **已修** | [CoachService.java](file:///Users/xiongmengyao/Desktop/AlgoFlow/backend/src/main/java/cn/algoflow/coach/CoachService.java#L69-L70) |
| 4 | `weakTopics` 只留薄弱或样本不足；`reason` 与排序一致；推荐加权只用过滤后专题 | **已修** | [CoachService.java](file:///Users/xiongmengyao/Desktop/AlgoFlow/backend/src/main/java/cn/algoflow/coach/CoachService.java#L24-L34)、[CoachService.java](file:///Users/xiongmengyao/Desktop/AlgoFlow/backend/src/main/java/cn/algoflow/coach/CoachService.java#L60-L72)（有一处次要权重细节见下） |
| 5 | 7 天计划不产生 1~5 分钟碎片（剩余 `<15` 分钟且已有任务不再塞新题） | **已修** | [CoachService.java](file:///Users/xiongmengyao/Desktop/AlgoFlow/backend/src/main/java/cn/algoflow/coach/CoachService.java#L85-L88) |
| 6 | CORS 放行 `127.0.0.1` 任意端口，`allowedHeaders` 至少含 `Content-Type`、`Accept` | **已修** | [WebConfiguration.java](file:///Users/xiongmengyao/Desktop/AlgoFlow/backend/src/main/java/cn/algoflow/coach/WebConfiguration.java#L10-L12) |
| 7 | 5 类中文错因建议区分文案；报告示例改中文；NEW 题 `reason` 按命中薄弱/样本区分 | **部分** | 代码已实现，但报告 JSON 示例块仍含旧 `advice`/`reason` 文案；`newReason` 零测试断言且有多末级专题边界问题 |
| 8 | `coach.mock` 落到 `application.properties`，`health` 读配置不写死 | **已修** | [application.properties](file:///Users/xiongmengyao/Desktop/AlgoFlow/backend/src/main/resources/application.properties#L8-L9)、[CoachController.java](file:///Users/xiongmengyao/Desktop/AlgoFlow/backend/src/main/java/cn/algoflow/coach/CoachController.java#L11-L18) |
| 9 | 补齐 7 类单元与 HTTP 测试 | **部分** | 7 类用例均已编码且静态无明显语法错，但 **Gradle 仍未编译与实跑通过**，部分 HTTP/边界断言偏浅 |

### 逐条细查

1. **清单 1（已修）**
   - [CoachService.java](file:///Users/xiongmengyao/Desktop/AlgoFlow/backend/src/main/java/cn/algoflow/coach/CoachService.java#L9-L14) 的 `clean()` 对 `legacyCompletedIds` 过滤 `id != null && catalog.get(id) != null`（`null`、空串、未知题号都会被过滤），不会在 `Set.copyOf` 触发 500 NPE，也不会污染 `completed`。
   - [CoachService.java](file:///Users/xiongmengyao/Desktop/AlgoFlow/backend/src/main/java/cn/algoflow/coach/CoachService.java#L18-L41) 计算 `ignoredLegacy` 并在 `analysis.summary` 追加 `已忽略 N 个无效或不在题库的 legacy id`。
   - [Statistics.java](file:///Users/xiongmengyao/Desktop/AlgoFlow/backend/src/main/java/cn/algoflow/coach/Statistics.java#L12) 同步增加 `id != null && !id.isBlank()` 防御；`candidates()` 也先走 `clean()`，因此 `/recommend` 和 `/review-plan` 同样免疫。
   - [CoachTest.java](file:///Users/xiongmengyao/Desktop/AlgoFlow/backend/src/test/java/cn/algoflow/coach/CoachTest.java#L53-L62) 与 [CoachHttpTest.java](file:///Users/xiongmengyao/Desktop/AlgoFlow/backend/src/test/java/cn/algoflow/coach/CoachHttpTest.java#L35-L42) 覆盖了 `null` 与未知 id（小瑕疵：HTTP 用例未顺带断言 `summary` 包含 legacy 忽略提示，仅单测断言了 `"2 个无效"`）。

2. **清单 2（已修）**
   - 原 `validate()` 已移除，[CoachService.java](file:///Users/xiongmengyao/Desktop/AlgoFlow/backend/src/main/java/cn/algoflow/coach/CoachService.java#L9-L17) 统一在入口通过 `clean()` 过滤 `catalog.get(s.problemId()) != null`；`analysis()` 仅用清洗后的记录统计薄弱专题、证据题号和错因，并在 `summary` 提示 `已忽略 N 条记录对应题目不在题库`。
   - 出参仍严格从 `catalog.all()` 构造，`NEW` 排除 `completed` 和 `latest`，满足出参校验要求；[CoachTools.java](file:///Users/xiongmengyao/Desktop/AlgoFlow/backend/src/main/java/cn/algoflow/coach/CoachTools.java#L13-L15) 同步移除了失效校验调用。

3. **清单 3（已修）**
   - [CoachService.java](file:///Users/xiongmengyao/Desktop/AlgoFlow/backend/src/main/java/cn/algoflow/coach/CoachService.java#L69-L70) 对 `topicId` 与 `difficulty` 均使用 `== null || .isBlank()` 判断，空字符串 `""` 与空白串按未筛选处理。
   - [CoachTest.java](file:///Users/xiongmengyao/Desktop/AlgoFlow/backend/src/test/java/cn/algoflow/coach/CoachTest.java#L55-L60) 验证了 `topicId=""`、`difficulty=""` 与 `null` 结果完全一致。

4. **清单 4（已修，含一处次要权重细节）**
   - [CoachService.java](file:///Users/xiongmengyao/Desktop/AlgoFlow/backend/src/main/java/cn/algoflow/coach/CoachService.java#L24-L34) 按当前状态计算 `unresolved` 与 `dependent`：当 `rows.size() >= 3 && unresolved == 0 && dependent == 0` 时直接剔除；排序函数 `weakness()`（未完成 4 分、待复习 2 分、其余 0 分）与 `reason` 口径完全统一，消除了“排第一却说未显示明显薄弱”及“已独立掌握仍称反复失败”的矛盾。
   - [CoachService.java](file:///Users/xiongmengyao/Desktop/AlgoFlow/backend/src/main/java/cn/algoflow/coach/CoachService.java#L67) `candidates()` 直接取过滤后的 `analysis(r).weakTopics()` 作为加权集合。
   - **发现的新/残余细节**：`candidates()` 中的 `weak` 是无权重区分的 `Set<String>`，将 `weakness > 0`（真正薄弱）和 `weakness == 0 && sampleSize < 3`（已独立 AC 但样本不足）赋予了相同的排序键 `0`（见 [CoachService.java](file:///Users/xiongmengyao/Desktop/AlgoFlow/backend/src/main/java/cn/algoflow/coach/CoachService.java#L67-L72)）。若同时存在“练过 1 次且 100% 独立 AC 的专题”和“存在未通过题的真正薄弱专题”，后者在 NEW 题排序中可能因 `Problem::id` 字典序靠后而被前者压过。

5. **清单 5（已修）**
   - [CoachService.java](file:///Users/xiongmengyao/Desktop/AlgoFlow/backend/src/main/java/cn/algoflow/coach/CoachService.java#L85-L88) 增加 `if (remaining < 15 && !tasks.isEmpty()) break;`，预算 26/30/51/60 等场景均不会产生 1~14 分钟碎片题，余数留空；预算 `<15` 分钟且当天无任务时仍保留单个短任务，逻辑合理。
   - 测试覆盖了 `15/26/30/40/51/60` 分钟，小瑕疵是 [CoachTest.java](file:///Users/xiongmengyao/Desktop/AlgoFlow/backend/src/test/java/cn/algoflow/coach/CoachTest.java#L75-L79) 未先断言 `day.tasks()` 非空，也未覆盖 `minutesPerDay < 15` 边界。

6. **清单 6（已修）**
   - [WebConfiguration.java](file:///Users/xiongmengyao/Desktop/AlgoFlow/backend/src/main/java/cn/algoflow/coach/WebConfiguration.java#L10-L12) 使用 Spring `allowedOriginPatterns("http://localhost:[*]","https://localhost:[*]","http://127.0.0.1:[*]","https://127.0.0.1:[*]")` 放行本地回环任意端口，并将 `allowedHeaders` 设为 `("Content-Type","Accept")`。
   - [CoachHttpTest.java](file:///Users/xiongmengyao/Desktop/AlgoFlow/backend/src/test/java/cn/algoflow/coach/CoachHttpTest.java#L43-L49) 对 `http://127.0.0.1:5173` 和 `https://127.0.0.1:43210` 发送了包含 `Content-Type, Accept` 的 `OPTIONS` 预检验证。

7. **清单 7（部分）**
   - **已到位**：[CoachService.java](file:///Users/xiongmengyao/Desktop/AlgoFlow/backend/src/main/java/cn/algoflow/coach/CoachService.java#L42-L51) 的 `advice()` 精准匹配前端 [PracticeForm.vue](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/components/PracticeForm.vue#L16) 全部 5 类中文错因（`思路错误`、`边界错误`、`代码实现错误`、`复杂度超时`、`知识点不熟悉`）并区分文案；[CoachService.java](file:///Users/xiongmengyao/Desktop/AlgoFlow/backend/src/main/java/cn/algoflow/coach/CoachService.java#L52-L58) 的 `newReason()` 按 `samples < 3` 与是否命中 `weak` 区分了 4 种理由。
   - **未完全收口处**：
     1. [dev-report-backend.md](file:///Users/xiongmengyao/Desktop/AlgoFlow/docs/dev-report-backend.md#L64-L69) 虽然把请求与响应的错因 `type` 改成了 `"边界错误"`，但第 69 行响应 JSON 示例中仍保留着修复前的旧 `reason`（`"练得少：证据不足，至少积累 3 次训练后再判断"`）和旧 `advice`（`"复盘该类错因，重做引用题并检查边界与复杂度"`），仅在文末第 119 行用文字补注，导致报告正文接口示例与实际代码自相矛盾。
     2. `newReason()` 的 4 种文案分支没有任何单测或 HTTP 断言覆盖；此外若某题包含多个 `leafTopicIds`（其中一个仅练 1 次 AC 进入 `weak`，另一个已满 3 次 AC），`samples` 跨专题合并计数会触发 `samples >= 3 && hit`，误报 `"补强当前薄弱专题"`。

8. **清单 8（已修）**
   - [application.properties](file:///Users/xiongmengyao/Desktop/AlgoFlow/backend/src/main/resources/application.properties#L8-L9) 已新增 `coach.mock=${COACH_MOCK:true}` 与 `coach.model-configured=${COACH_MODEL_CONFIGURED:false}`；[CoachController.java](file:///Users/xiongmengyao/Desktop/AlgoFlow/backend/src/main/java/cn/algoflow/coach/CoachController.java#L11-L18) 通过 `@Value` 注入并输出到 `GET /api/health`。
   - [CoachTest.java](file:///Users/xiongmengyao/Desktop/AlgoFlow/backend/src/test/java/cn/algoflow/coach/CoachTest.java#L92-L93) 验证了非默认布尔参数；[CoachHttpTest.java](file:///Users/xiongmengyao/Desktop/AlgoFlow/backend/src/test/java/cn/algoflow/coach/CoachHttpTest.java#L13) 验证了默认 `$.mock=true`（可顺带校验 `$.status` 与 `$.modelConfigured`）。

9. **清单 9（部分）**
   - **测试用例已补写**：7 项要求（legacy `null`、未知 `problemId` 忽略、空字符串筛选、`weakTopics` 不含非薄弱、计划无碎片时长、三接口完整 12 字段 Session 的 200 HTTP 测试、CORS 预检 `127.0.0.1`）均已在 [CoachTest.java](file:///Users/xiongmengyao/Desktop/AlgoFlow/backend/src/test/java/cn/algoflow/coach/CoachTest.java#L53-L94) 和 [CoachHttpTest.java](file:///Users/xiongmengyao/Desktop/AlgoFlow/backend/src/test/java/cn/algoflow/coach/CoachHttpTest.java#L25-L50) 中编码，静态走查 Java 17 语法、导入及断言逻辑未见编译错误或必败断言。
   - **未闭环与覆盖不足**：
     1. **所有测试至今未成功编译和执行**：[dev-report-backend.md](file:///Users/xiongmengyao/Desktop/AlgoFlow/docs/dev-report-backend.md#L113) 与 [backend-fix-done.md](file:///Users/xiongmengyao/Desktop/AlgoFlow/docs/dev/backend-fix-done.md#L17) 均如实报告 Gradle 在编译前因 `libnative-platform.dylib` 加载失败退出（退出码 1），且缺少 Wrapper。本轮全部代码改动和新增测试仍停留在“未经编译/运行验证”状态。
     2. [CoachHttpTest.java](file:///Users/xiongmengyao/Desktop/AlgoFlow/backend/src/test/java/cn/algoflow/coach/CoachHttpTest.java#L25-L34) 的三接口完整 Session 200 测试仅断言了 HTTP 200 和 `$.mode == "RULE_FALLBACK"`，未校验响应结构字段（`weakTopics`/`errorPatterns`/`items`/`days`）及空字符串筛选后候选非空；`CoachTest` 未覆盖 `newReason` 分支及“AC 但待复习 / 练得少”专题理由。

---

## 二、越界改动与接口契约核查

### 1. 禁止区域与范围检查
- **未发现越界修改前端代码的迹象**：静态核验了 [package.json](file:///Users/xiongmengyao/Desktop/AlgoFlow/package.json)、[src/App.vue](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/App.vue)、[src/components/PracticeForm.vue](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/components/PracticeForm.vue)、[src/lib/practice.js](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/lib/practice.js)、[src/data/problem-catalog.json](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/data/problem-catalog.json)，保持原状；`backend/` 内未复制题库，未接入真模型、未读取密钥、未改动 `CoachTools` 候选容量、未拆分 DTO，遵守了任务书“不要做”边界。
- **范围与流程备注**：除 `backend/` 和 [dev-report-backend.md](file:///Users/xiongmengyao/Desktop/AlgoFlow/docs/dev-report-backend.md) 外，按任务流程新增了 [backend-fix-done.md](file:///Users/xiongmengyao/Desktop/AlgoFlow/docs/dev/backend-fix-done.md)。由于本次只读复审不能运行命令，无法执行 `git status` / `git diff --stat` 对全仓库做机械核对；且代码目前仍留在原分支未切独立分支，合并前须本地运行 git 命令最终确认。

### 2. 接口路径与出参结构检查
对照 [ai-coach-decision.md](file:///Users/xiongmengyao/Desktop/AlgoFlow/docs/ai-coach-decision.md#L33-L40) 第 3 节，[CoachController.java](file:///Users/xiongmengyao/Desktop/AlgoFlow/backend/src/main/java/cn/algoflow/coach/CoachController.java#L15-L21) 与 [Models.java](file:///Users/xiongmengyao/Desktop/AlgoFlow/backend/src/main/java/cn/algoflow/coach/Models.java#L20-L29) **完全未改动接口路径与出参结构**：
- `POST /api/coach/analysis` → `{mode, weakTopics:[{topicId,name,reason,evidenceProblemIds,sampleSize}], errorPatterns:[{type,count,advice}], summary}`
- `POST /api/coach/recommend` → `{mode, items:[{problemId,kind,reason}]}`
- `POST /api/coach/review-plan` → `{mode, days:[{day,tasks:[{problemId,action,reason,estimatedMinutes}]}]}`
- `GET /api/health` → `{status, modelConfigured, mock}`

---

## 三、必须再修的问题清单

### P0（阻塞合并与验收，必须完成）
1. **在可运行 Gradle 的本机完成真实编译、测试与启动验证，并补齐 Gradle Wrapper**
   - 在 Java 17 + Gradle 8.14.8 环境执行 `gradle wrapper --gradle-version 8.14.8 && ./gradlew test && ./gradlew bootRun`，实证依赖解析（Spring Boot 3.5.16、LangChain4j 1.17.2）、全部单元与 HTTP 测试通过、无密钥启动正常，并将真实测试输出与接口抓包更新到 [dev-report-backend.md](file:///Users/xiongmengyao/Desktop/AlgoFlow/docs/dev-report-backend.md)。
2. **执行 `git status` / `git diff --stat` 核验零越界并切至独立分支**
   - 确认 `src/`、`tests/` 及根目录文件零改动后，按规格将 `backend/` 与文档迁至独立功能分支再合并。

### P1（合并前应修）
3. **同步修正 [dev-report-backend.md](file:///Users/xiongmengyao/Desktop/AlgoFlow/docs/dev-report-backend.md#L69) 的响应 JSON 示例**
   - 直接将第 69 行响应 JSON 中的 `reason` 更新为 `"存在未通过题待修复：1 题；证据不足，至少积累 3 次训练后再判断"`、`advice` 更新为 `"补测空集、最小最大值及临界边界，检查下标与条件"`，避免正文示例与代码和文末说明互相打架。
4. **加固测试断言，补齐高价值盲区**
   - [CoachHttpTest.java](file:///Users/xiongmengyao/Desktop/AlgoFlow/backend/src/test/java/cn/algoflow/coach/CoachHttpTest.java#L25-L34)：在三接口完整 Session 200 测试中补充对 `$.weakTopics`、`$.errorPatterns[0].advice`、`$.items`（非空且首题为 `REDO`）、`$.days`（长度 7 且任务非空）的结构与内容断言，在 `emptyAnalysisAndHealth` 补充 `$.status`、`$.modelConfigured` 断言。
   - [CoachTest.java](file:///Users/xiongmengyao/Desktop/AlgoFlow/backend/src/test/java/cn/algoflow/coach/CoachTest.java#L72-L81)：在 `plansDoNotAddTinyRemainderTasks` 中先断言每天 `day.tasks()` 非空，并补充 `minutesPerDay < 15` 边界与 `newReason` 4 类文案分支单测。

### P2（建议顺手优化）
5. **区分“真正薄弱专题”与“样本不足专题”的推荐排序权重及多专题理由判定**
   - 在 [CoachService.java](file:///Users/xiongmengyao/Desktop/AlgoFlow/backend/src/main/java/cn/algoflow/coach/CoachService.java#L67-L72) 中让 `weakness > 0` 的薄弱专题优先级高于 `weakness == 0 && sampleSize < 3` 的样本不足专题，避免 1 次独立 AC 专题的新题排在反复失败专题之前；同时在 `newReason()` 中按单专题维度判断是否真正命中薄弱专题。
