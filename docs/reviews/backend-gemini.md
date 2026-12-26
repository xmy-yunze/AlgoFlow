# 后端代码审查报告（`backend/` mock 版）

审查依据：[ai-coach-decision.md](file:///Users/xiongmengyao/Desktop/AlgoFlow/docs/ai-coach-decision.md)、[dev-backend-task.md](file:///Users/xiongmengyao/Desktop/AlgoFlow/docs/dev-backend-task.md)、[dev-report-backend.md](file:///Users/xiongmengyao/Desktop/AlgoFlow/docs/dev-report-backend.md) 及 `backend/` 全部源码与测试（只读静态审查，未执行构建或 git 命令）。

---

## 1. 规格接口与规则口径符合度

| 检查项 | 结论 | 依据与说明 |
|---|---|---|
| 完成状态：看数组最后一条、不按 `recordedAt` 排序、无记录时 `legacyCompletedIds` 兜底 | **符合** | [Statistics.java](file:///Users/xiongmengyao/Desktop/AlgoFlow/backend/src/main/java/cn/algoflow/coach/Statistics.java#L4-L19) 按入参顺序覆盖 `latest.put(s.problemId(), s)`，仅对 `!latest.containsKey(id)` 使用 `legacy` 兜底，与前端 [practice.js](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/lib/practice.js#L1-L10) 一致。 |
| 待复习判定：最新 AC 且 `masteryPercent < 80` 或 `assistanceLevel != INDEPENDENT` | **符合** | [Statistics.java](file:///Users/xiongmengyao/Desktop/AlgoFlow/backend/src/main/java/cn/algoflow/coach/Statistics.java#L12-L17) 与前端 [trainingLog.js](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/lib/trainingLog.js#L5-L7) 完全一致。 |
| 独立 AC（全历史）与 `masteryPercent` 缺省（`selfRating × 20`） | **符合** | [Statistics.java](file:///Users/xiongmengyao/Desktop/AlgoFlow/backend/src/main/java/cn/algoflow/coach/Statistics.java#L9) 扫描全历史；[Models.java](file:///Users/xiongmengyao/Desktop/AlgoFlow/backend/src/main/java/cn/algoflow/coach/Models.java#L12) 实现 `mastery()` 缺省换算。 |
| `Session` 字段完整与未知字段容忍 | **基本符合** | [Models.java](file:///Users/xiongmengyao/Desktop/AlgoFlow/backend/src/main/java/cn/algoflow/coach/Models.java#L7-L13) 完整覆盖 12 个字段（含可选 `updatedAt`），`Session` 标有 `@JsonIgnoreProperties(ignoreUnknown = true)` 且 [application.properties](file:///Users/xiongmengyao/Desktop/AlgoFlow/backend/src/main/resources/application.properties#L4) 全局关闭未知字段报错。但 `Request` 本身未加 `@JsonIgnoreProperties`，且三接口共用同一 `Request` DTO 存在跨接口校验耦合。 |
| 推荐题真实 `id` 且 `NEW` 不在已完成集合 | **符合** | [CoachService.java](file:///Users/xiongmengyao/Desktop/AlgoFlow/backend/src/main/java/cn/algoflow/coach/CoachService.java#L37-L47) 仅从 [Catalog.java](file:///Users/xiongmengyao/Desktop/AlgoFlow/backend/src/main/java/cn/algoflow/coach/Catalog.java) 内存索引取题；`NEW` 仅赋予 `!latest.containsKey && !completed.contains` 的题目，严格排除已完成（含 `legacyCompletedIds`）与已练过题目。 |
| 4 个接口契约（路径、入参、出参、`mode`/`health`） | **基本符合（有细节偏差）** | [CoachController.java](file:///Users/xiongmengyao/Desktop/AlgoFlow/backend/src/main/java/cn/algoflow/coach/CoachController.java#L10-L16) 路径与返回结构符合规格第 3 节，`mode` 为 `RULE_FALLBACK`，`/api/health` 返回 `{status:"UP", modelConfigured:false, mock:true}`。偏差点：① 未提供规格第 2 节要求的 `coach.mock` 配置项（当前硬编码）；② 薄弱专题“三类原因”判定与排序存在逻辑割裂（见第 4 节）。 |
| 题库只读加载与专题名映射 | **符合** | [Catalog.java](file:///Users/xiongmengyao/Desktop/AlgoFlow/backend/src/main/java/cn/algoflow/coach/Catalog.java#L14-L28) 启动时加载 `${coach.catalog-path}`（默认 `../src/data/problem-catalog.json`），未复制题库进 `backend/`；[topic-names.json](file:///Users/xiongmengyao/Desktop/AlgoFlow/backend/src/main/resources/topic-names.json) 全部 55 项与 [topics.js](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/data/topics.js) 一致，未知专题回退 `topicId`。 |

---

## 2. 越界改动检查

> 注：因本次审查禁止运行命令，无法执行 `git status` / `git diff` 覆盖全部文件列表；以下结论基于对关键禁止区域的逐文件核验。

- **未发现越界改动迹象**：核验了 [package.json](file:///Users/xiongmengyao/Desktop/AlgoFlow/package.json)、[index.html](file:///Users/xiongmengyao/Desktop/AlgoFlow/index.html)、[vite.config.js](file:///Users/xiongmengyao/Desktop/AlgoFlow/vite.config.js)、[vercel.json](file:///Users/xiongmengyao/Desktop/AlgoFlow/vercel.json)、[README.md](file:///Users/xiongmengyao/Desktop/AlgoFlow/README.md)、[src/App.vue](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/App.vue)、[src/data/topics.js](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/data/topics.js)、[src/lib/practice.js](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/lib/practice.js)、[src/lib/statistics.js](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/lib/statistics.js)、[src/lib/recommendations.js](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/lib/recommendations.js)、[src/lib/trainingLog.js](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/lib/trainingLog.js)、[src/lib/backupImport.js](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/lib/backupImport.js)、[src/pages/ReviewPage.vue](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/pages/ReviewPage.vue)，均保持原状；`src/lib/coachApi.js` 不存在；`backend/` 内未复制 `problem-catalog.json`。
- **流程与复核提醒**：开发报告已如实说明因 `.git` 权限限制未切出独立分支，当前代码直接落在原分支上且未提交；合并前须在本地运行 `git status` 确认 `tests/` 与其他目录未被意外修改，并按规格切至独立分支。

---

## 3. mock 模式是否无密钥可启动

- **代码静态结论：是，无密钥依赖。**
  - [build.gradle](file:///Users/xiongmengyao/Desktop/AlgoFlow/backend/build.gradle#L10-L16) 仅引入 `spring-boot-starter-web`、`spring-boot-starter-validation` 和核心库 `dev.langchain4j:langchain4j:1.17.2`，未引入任何 LangChain4j Spring Boot starter 或 OpenAI/模型 provider 依赖。
  - [CoachAiService.java](file:///Users/xiongmengyao/Desktop/AlgoFlow/backend/src/main/java/cn/algoflow/coach/CoachAiService.java) 和 [CoachTools.java](file:///Users/xiongmengyao/Desktop/AlgoFlow/backend/src/main/java/cn/algoflow/coach/CoachTools.java) 未加 `@Component` / `@Service` / `@Bean`，启动时不会被 Spring 实例化，也不读取任何 API Key 环境变量。
- **实际可启动性尚未实测（高风险）：**
  - 开发环境未能执行 Gradle，`backend/gradlew` 等 Wrapper 文件缺失，依赖下载（`org.springframework.boot:3.5.16`、`dev.langchain4j:langchain4j:1.17.2`）、Java 17 编译及 `bootRun` 均未实测。
  - 默认 `coach.catalog-path=../src/data/problem-catalog.json` 强绑定工作目录为 `backend/`；若在仓库根目录或通过 IDE 直接启动且未配置 `CATALOG_PATH`，应用会在 `Catalog` 构造阶段直接抛 `IOException` 启动失败。

---

## 4. 测试覆盖与明显 Bug

### 4.1 测试覆盖评估

- **已有覆盖**（[CoachTest.java](file:///Users/xiongmengyao/Desktop/AlgoFlow/backend/src/test/java/cn/algoflow/coach/CoachTest.java)、[CoachHttpTest.java](file:///Users/xiongmengyao/Desktop/AlgoFlow/backend/src/test/java/cn/algoflow/coach/CoachHttpTest.java)）：覆盖了数组最后一条优先、历史独立 AC、`legacyCompletedIds` 兜底、待复习阈值（79/80/SOLUTION）、缺省 `masteryPercent`、推荐题真实 id 与 NEW 排除已完成、空 `sessions` 证据不足提示，以及部分 400 校验。
- **关键覆盖盲区**：
  1. **全部测试从未真正执行过**，无法保证编译通过或断言通过。
  2. **HTTP 正常路径严重不足**：[CoachHttpTest.java](file:///Users/xiongmengyao/Desktop/AlgoFlow/backend/src/test/java/cn/algoflow/coach/CoachHttpTest.java#L10-L23) 未测试过任何包含完整 12 字段 `Session` 的 POST 请求，也未测试 `/api/coach/recommend` 与 `/api/coach/review-plan` 的 200 成功响应。
  3. **核心业务分支未测**：未测薄弱专题 3 类原因归类与排序、错因频次去重统计、`limit` 参数、推荐优先级（未通过 → 待复习 → 薄弱新题）、`topicId`/`difficulty` 筛选、`HINT` 辅助级别、未知 `problemId` 返回 400、CORS 预检以及 [CoachTools.java](file:///Users/xiongmengyao/Desktop/AlgoFlow/backend/src/main/java/cn/algoflow/coach/CoachTools.java)。

### 4.2 发现的明显 Bug 与逻辑缺陷

1. **`legacyCompletedIds` 包含 `null` 会直接触发 HTTP 500 `NullPointerException`**
   - 位置：[Models.java](file:///Users/xiongmengyao/Desktop/AlgoFlow/backend/src/main/java/cn/algoflow/coach/Models.java#L17)、[Statistics.java](file:///Users/xiongmengyao/Desktop/AlgoFlow/backend/src/main/java/cn/algoflow/coach/Statistics.java#L11-L18)、[ApiErrors.java](file:///Users/xiongmengyao/Desktop/AlgoFlow/backend/src/main/java/cn/algoflow/coach/ApiErrors.java)
   - 原因：`legacyCompletedIds` 为 `List<String>`，元素未加 `@NotBlank`；当请求传入 `{"sessions":[], "legacyCompletedIds":[null]}` 时，`HashSet.add(null)` 成功，随后 `Set.copyOf(completed)` 抛 `NullPointerException`，而 `ApiErrors` 未捕获该异常，直接返回 500。此外 `validate()` 未检查 `legacyCompletedIds` 是否在题库中，非法/未知 ID 会污染 `completed` 集合与 `analysis` 汇总题数。

2. **前端传入空字符串 `topicId: ""` 或 `difficulty: ""` 时推荐与计划全部返回空列表**
   - 位置：[CoachService.java](file:///Users/xiongmengyao/Desktop/AlgoFlow/backend/src/main/java/cn/algoflow/coach/CoachService.java#L39-L40)
   - 原因：过滤条件仅判断 `r.topicId() == null` 与 `r.difficulty() == null`。而现有前端（[App.vue](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/App.vue#L37-L38)、[recommendations.js](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/lib/recommendations.js#L11)）用空字符串 `""` 表示“全部专题/全部难度”。若前端直接序列化筛选状态发送，所有题目都会被滤掉。

3. **薄弱专题理由判定与薄弱度排序矛盾，且无薄弱迹象的专题也会混入 `weakTopics`**
   - 位置：[CoachService.java](file:///Users/xiongmengyao/Desktop/AlgoFlow/backend/src/main/java/cn/algoflow/coach/CoachService.java#L17-L38)
   - 表现 A（**口径自相矛盾**）：当某专题有 ≥3 条记录且只有 1 次未通过（例如两道 AC + 一道 WA，最新仍未通过），`failed == 1 < 2` 且 `dependent == 0`，`reason` 会落入 `"当前样本未显示明显薄弱，继续观察"`；但 `weakness()` 给未完成题计 4 分，导致该专题排在 `weakTopics` 第一位，同时文案却说“未显示明显薄弱”。反之，某题历史上 WA 两次后最终独立 AC 100%，`reason` 仍写 `"反复失败：2 次未通过尝试"`，但 `weakness()` 为 0 分。
   - 表现 B（**非薄弱专题污染推荐加权**）：全部已独立掌握（`weakness == 0`）的专题仍会被放入 `weakTopics` 返回，且 [candidates()](file:///Users/xiongmengyao/Desktop/AlgoFlow/backend/src/main/java/cn/algoflow/coach/CoachService.java#L38-L43) 直接把 `analysis(r).weakTopics()` 全部当薄弱专题用于新题提权。

4. **7 天计划的时间分配产生无意义的 1～5 分钟碎片任务**
   - 位置：[CoachService.java](file:///Users/xiongmengyao/Desktop/AlgoFlow/backend/src/main/java/cn/algoflow/coach/CoachService.java#L54-L57)
   - 原因：`while (remaining > 0)` 每次固定扣 `Math.min(25, remaining)`。当 `minutesPerDay = 30`（正是报告和单测里的样例）时，每天会分配“第 1 题 25 分钟 + 第 2 题 **5 分钟**”；当 `minutesPerDay = 26` 时会给第二道算法题分配 **1 分钟**。

5. **CORS 配置漏掉 `127.0.0.1` 且请求头过严**
   - 位置：[WebConfiguration.java](file:///Users/xiongmengyao/Desktop/AlgoFlow/backend/src/main/java/cn/algoflow/coach/WebConfiguration.java#L9-L14)
   - 原因：仅放行 `http(s)://localhost:[*]`，未放行 `http(s)://127.0.0.1:[*]`；`allowedHeaders("Content-Type")` 在前端或代理附加其他非 safelist 请求头时会触发预检失败。

6. **`CoachTools.candidates()` 上限写死为 3 题，无法满足后续接真模型时的推荐与 7 天计划**
   - 位置：[CoachTools.java](file:///Users/xiongmengyao/Desktop/AlgoFlow/backend/src/main/java/cn/algoflow/coach/CoachTools.java#L12)
   - 原因：工具方法直接调用 `service.recommend(request).items()`（最多 3 道），导致未来 AI 既无候选空间可筛选，也绝对凑不出 7 天复习计划所需的题目数量。

7. **其余接口与文案细节缺陷**
   - [CoachService.java](file:///Users/xiongmengyao/Desktop/AlgoFlow/backend/src/main/java/cn/algoflow/coach/CoachService.java#L45)：所有 `NEW` 题的 `reason` 恒定输出 `"补充专题训练；样本不足时仅供探索"`，即使样本充足且命中薄弱专题也是如此。
   - [CoachService.java](file:///Users/xiongmengyao/Desktop/AlgoFlow/backend/src/main/java/cn/algoflow/coach/CoachService.java#L30)：全部错因类型共用同一句硬编码建议，未按前端 5 类错因区分；且报告示例用了 `"BOUNDARY"`，与前端实际值（[PracticeForm.vue](file:///Users/xiongmengyao/Desktop/AlgoFlow/src/components/PracticeForm.vue#L16) 中的 `'边界错误'` 等中文）不一致。
   - [Models.java](file:///Users/xiongmengyao/Desktop/AlgoFlow/backend/src/main/java/cn/algoflow/coach/Models.java#L14-L17)：3 个 POST 接口共用一个 `Request`，若调用 `/analysis` 时附带非法 `count`/`days`/`minutesPerDay` 会被误拒；`Request` 未标 `@JsonIgnoreProperties(ignoreUnknown = true)`；`Session.note` 无长度校验（前端限制 10000 字）。

---

## 5. 必须修的问题清单（按严重程度）与建议

### P0（阻塞验收，合并前必须修）

1. **补齐本地编译、测试与启动实证，并生成 Gradle Wrapper**
   - 建议：在本机 Java 17 + Gradle 8.x 环境下执行 `gradle wrapper --gradle-version 8.14.8`、`./gradlew test`、`./gradlew bootRun`，验证 `spring-boot 3.5.16` 与 `langchain4j 1.17.2` 真实可解析、无编译/启动错误，并用真实请求验证 4 个接口；更新报告中的运行结果。
2. **修复 `legacyCompletedIds` 含 `null` 导致 500 NPE 及未校验题库 ID 的问题**
   - 建议：在 [Models.java](file:///Users/xiongmengyao/Desktop/AlgoFlow/backend/src/main/java/cn/algoflow/coach/Models.java#L17) 将其改为 `List<@NotBlank String> legacyCompletedIds`；在 [CoachService.java](file:///Users/xiongmengyao/Desktop/AlgoFlow/backend/src/main/java/cn/algoflow/coach/CoachService.java#L9-L12) 校验（或过滤）`legacyCompletedIds` 中不存在于题库的 ID；在 [Statistics.java](file:///Users/xiongmengyao/Desktop/AlgoFlow/backend/src/main/java/cn/algoflow/coach/Statistics.java#L11) 防御 `null` 元素。
3. **核验 git 状态并切至独立功能分支**
   - 建议：在本地执行 `git status` 确认 `src/`、`tests/` 及根目录文件零改动后，切出独立分支提交 `backend/` 与报告，避免直接污染原分支。

### P1（前后端联调前应修）

4. **兼容 `topicId` / `difficulty` 空字符串 `""`**
   - 建议：在 [CoachService.java](file:///Users/xiongmengyao/Desktop/AlgoFlow/backend/src/main/java/cn/algoflow/coach/CoachService.java#L39-L40) 改为 `r.topicId() == null || r.topicId().isBlank()`（`difficulty` 同理），避免与前端“全部”筛选态 `""` 冲突。
5. **修复薄弱专题归类与排序口径不一致**
   - 建议：在 [CoachService.java](file:///Users/xiongmengyao/Desktop/AlgoFlow/backend/src/main/java/cn/algoflow/coach/CoachService.java#L17-L38) 统一基于当前状态与历史失败次数判定原因（如存在当前未完成题时明确标注“存在未通过题待修复”而非“未显示明显薄弱”），并在 `candidates()` 中只将 `weakness > 0`（或样本不足）的专题视为薄弱专题加权。
6. **修复 7 天计划碎片时间分配**
   - 建议：在 [CoachService.java](file:///Users/xiongmengyao/Desktop/AlgoFlow/backend/src/main/java/cn/algoflow/coach/CoachService.java#L54-L57) 设定单题最小时长门槛（如剩余 `< 15` 分钟且当天已有任务时不再强塞新题，或把少量余数合并给当天已有任务），避免生成 1～5 分钟的无效任务。
7. **补全 HTTP 正常路径与核心业务单测**
   - 建议：在 [CoachHttpTest.java](file:///Users/xiongmengyao/Desktop/AlgoFlow/backend/src/test/java/cn/algoflow/coach/CoachHttpTest.java) 增加携带完整 12 字段 `Session` 的三接口 200 测试、未知 `problemId` 400 测试、`legacyCompletedIds: [null]` 400 测试及 CORS 测试；在 [CoachTest.java](file:///Users/xiongmengyao/Desktop/AlgoFlow/backend/src/test/java/cn/algoflow/coach/CoachTest.java) 增加薄弱专题 3 类原因、错因去重计数、推荐优先级与筛选过滤测试。
8. **放宽本地 CORS 到 `127.0.0.1`**
   - 建议：在 [WebConfiguration.java](file:///Users/xiongmengyao/Desktop/AlgoFlow/backend/src/main/java/cn/algoflow/coach/WebConfiguration.java#L10-L11) 增加 `http://127.0.0.1:[*]`、`https://127.0.0.1:[*]`，并按需放宽 `allowedHeaders`（如 `Content-Type`、`Accept`）。

### P2（体验优化与接入真模型前改进）

9. **调整 `CoachTools.candidates()` 候选容量**：接真模型前改为支持返回合理上限（如 15～30 道）的候选池，供推荐与 7 天计划使用。
10. **拆分三接口请求 DTO 或补齐 `Request` 注解**：拆分 `AnalysisRequest` / `RecommendRequest` / `ReviewPlanRequest` 解除字段校验耦合，并补充 `@JsonIgnoreProperties(ignoreUnknown = true)`、对 `Session.note` 增加合理长度上限（如 `@Size(max = 10000)`）。
11. **补齐 `coach.mock` 配置开关与差异化文案**：在 [application.properties](file:///Users/xiongmengyao/Desktop/AlgoFlow/backend/src/main/resources/application.properties) 显式声明 `coach.mock=true` 并由 `CoachController` 读取；根据样本量区分 `NEW` 题理由，并针对前端 5 类中文错因提供对应建议；修正 [dev-report-backend.md](file:///Users/xiongmengyao/Desktop/AlgoFlow/docs/dev-report-backend.md#L64) 中的示例错因值与前端保持一致。
