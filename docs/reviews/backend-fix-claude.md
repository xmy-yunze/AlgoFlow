I need to list backend files without running commands... I'll use read_file on directories? Try.
# 后端修复轮复审报告

**范围**：只读核对了 `docs/dev-backend-fix-task.md`、`docs/ai-coach-decision.md`、两份报告，以及 `backend/` 下的 Java 源码、测试和 `application.properties`。我没有运行任何命令，所以结论只来自读代码；也没法用 git 核对 `src/` 有没有被改过。

**总体结论**：清单 1–9 在代码层面基本都改到位了，没发现修复带出的明显逻辑回归。最大的问题是**所有测试从来没编译、运行过**（报告里如实写了 Gradle 原生库加载失败），所以下面说的"已修"都只是看代码得出的判断，还没有被测试证实。

---

## 逐条核对

### 1. legacyCompletedIds 含 null —— 已修
- `CoachService.clean()` 会过滤掉 `null` 和不在题库里的 legacy id。`Statistics.from` 里也加了 `id != null && !isBlank()` 兜底，所以不会 500。
- 无效 legacy 不会进入 `completed`。summary 会追加"已忽略 N 个无效或不在题库的 legacy id"。
- 测试：
  - `cleanedInputAndBlankFilters` 断言了"2 个无效"，并且断言 `Statistics.from([null])` 的 completed 为空。
  - HTTP 用例 `unknownAndNullLegacyAreIgnored` 发了 `[null,"missing"]`，但**只断言了 session 的忽略提示，没断言 legacy 的忽略提示**。属于小缺口。

### 2. 未知 problemId 不再整请求 400 —— 已修
- 三个接口都走 `clean()`，未知题号的记录直接丢弃。analysis 的 summary 会提示"已忽略 N 条记录对应题目不在题库"。
- 推荐和计划用的都是清洗后的数据，出参只从 `catalog.all()` 生成，题号都是真的。
- recommend 和 review-plan 的出参没有 summary 字段，所以这两个接口不提示忽略数量。这是出参结构不允许改造成的，可以接受，报告里也写明了。
- 单测断言了带脏数据和不带脏数据时，推荐、计划结果完全相同。

### 3. topicId/difficulty 为空字符串按未筛选处理 —— 已修
- `candidates()` 里对 `null` 和 `isBlank()` 都不做过滤（纯空格也算未筛选，可以接受）。
- 单测和三接口完整 Session 的 HTTP 用例都带了 `""`。

### 4. weakTopics 只保留真正薄弱的专题，reason 与排序口径一致 —— 已修
- 判断逻辑：样本 ≥3、且没有未通过题、且没有待复习题的专题会被排除。剩下的只有"有未通过题 / 有待复习题 / 样本不足"三种。
- reason 按"未通过 > 待复习 > 练得少"取，和 `weakness` 打分（4/2/0）方向一致，不会出现"排第一却说没有明显薄弱"。
- 推荐加权用的是 `analysis(r).weakTopics()`，也就是过滤后的专题。
- 有一个小副作用（P2）：加权集合被 `r.limit()` 截断（默认 3）。如果 recommend 请求里带了 limit=1，推荐排序就会跟着变。这个参数本来只对 analysis 有意义。不算违反清单，但口径有点暗耦合。
- 测试 `masteredTopicsExcludedAndCurrentFailureExplained` 覆盖了"3 条全 AC 时不出现"和"最后一条 WA 时 reason 写未通过"。

### 5. 7 天计划不产生碎片时长 —— 已修
- 规则：当天已有任务且剩余不足 15 分钟就 `break`，余数留空，清单允许这样做。
- 每天预算本身小于 15 分钟时，仍允许排一个短任务，这符合"当天已有任务"这个前提。
- 测试覆盖了 15/26/30/40/51/60 六种预算，断言每个任务 ≥15 分钟、每天合计 ≤预算。没有覆盖预算 <15 的情况（P2）。

### 6. CORS —— 已修
- 放行 `http(s)://localhost:[*]`、`http(s)://127.0.0.1:[*]`，allowedHeaders 为 Content-Type、Accept。
- 配了 `FRONTEND_ORIGINS` 时，`allowedOrigins` 和 `allowedOriginPatterns` 在 Spring 里是两个独立字段，不会把回环地址覆盖掉。
- 测试 `loopbackCorsPreflight` 覆盖了两种协议、不同端口，并检查了返回的 Allow-Origin 和 Allow-Headers。

### 7. 错因建议和 NEW 题理由 —— 已修（文档有小瑕疵）
- `advice()` 对 5 类中文错因各给一条不同文案，其他值走默认文案。测试断言了 5 条建议互不相同。
- `newReason` 按"是否命中薄弱专题"和"相关样本是否 ≥3"组合出四种理由，满足要求。
- 文档瑕疵：报告"接口示例"一节的响应 JSON 里还是旧文案（`advice: "复盘该类错因……"`、reason 为"练得少……"）。修复轮只在文末用一段文字补充说明，没有改示例本身，前端照着示例联调容易误会（P2）。

### 8. coach.mock 落到配置，health 读配置 —— 已修
- `application.properties` 新增了 `coach.mock=${COACH_MOCK:true}` 和 `coach.model-configured=${COACH_MODEL_CONFIGURED:false}`。Controller 通过 `@Value` 注入，`/health` 返回配置值，不再写死。
- 单测用 `new CoachController(service,false,true)` 验证了非默认值。HTTP 测试只断言了 `mock=true`，没断言 `modelConfigured=false`（小缺口）。
- 注意：设 `COACH_MOCK=false` 后 health 会显示 `mock:false`，但实际仍走规则 mock，健康检查会误导人。报告写明了这一点。建议在接真模型前，要么不允许设为 false，要么在 health 里另外标明（P2）。

### 9. 补测试 —— 部分
- 清单要求的 7 类用例**都写了**：legacy null、未知 problemId、空字符串筛选、weakTopics 不含非薄弱、计划无碎片、三接口完整 Session 的 HTTP 200、CORS 预检 127.0.0.1。
- 但是：
  - **测试一次都没跑过**。编译能不能过、断言对不对，都没验证。
  - 三接口完整 Session 的 HTTP 用例只断言了 `status 200` 和 `mode`，没校验 analysis 的 weakTopics、recommend 的 items、review-plan 的 7 天结构等出参结构。
  - legacy 的忽略提示、health 的 `modelConfigured` 默认值，HTTP 层都没断言。

---

## 越界与契约检查
- **接口路径**：`/api/health`、`/api/coach/analysis`、`/api/coach/recommend`、`/api/coach/review-plan` 都没变。
- **出参结构**：`Analysis`、`Recommendation`、`Plan`、`Day`、`Task`、`Item`、`WeakTopic`、`ErrorPattern` 这几个出参的字段都没变；health 仍是 status/modelConfigured/mock 三个字段。
- **入参**：`Request` 和 `Session` 的字段和校验注解与原设计一致。未知 problemId 现在从"拒绝"改成"忽略"，这是清单要求的行为变化。
- **CoachTools**：只删除了已失效的输入校验调用，候选容量和 DTO 拆分都没动，符合"本轮不做"。
- **src/ 越界**：backend 读到的东西里没发现写 src/ 的迹象，只读取了 `../src/data/problem-catalog.json`。但我这次不能运行 git，**无法独立确认 src/ 没被改**。完成记录里提到的"git diff --stat 无差异"，对 backend 这类未跟踪文件也说明不了问题。建议合并前人工执行 `git status` 确认 `src/` 干净。

---

## 必须再修 / 必须补的问题清单

1. **（阻塞）在能跑 Gradle 8.14.x + JDK 17 的环境里实际执行 `gradle test`**，并生成 Wrapper，把真实的测试结果写进报告。没跑过之前，第 1–9 条都不能算验收通过。
2. **补强三接口完整 Session 的 HTTP 用例断言**：
   - analysis：`weakTopics[0].topicId`、`errorPatterns[0].type == "边界错误"`，以及 summary 存在。
   - recommend：`items[0].kind == "REDO"`、`items[0].problemId == "LUOGU:P2249"`。
   - review-plan：`days` 长度为 7，且 `tasks[*].estimatedMinutes` ≥15。
3. **`unknownAndNullLegacyAreIgnored` 补断言**：summary 包含"无效或不在题库的 legacy id"。
4. **合并前人工确认 `git status` 里 `src/` 没有改动。**

### 建议修（P2，不阻塞）
- 推荐加权不要受 `limit` 截断：内部调用 analysis 时用固定上限，或者直接取全部过滤后的专题。
- 把报告"接口示例"里的旧 advice 和 reason 文案换成当前文案。
- `coach.mock=false` 时 health 会误报，建议加说明字段或在启动时拒绝这个配置。
- 补一个预算 <15 分钟的计划用例，以及 health 默认 `modelConfigured=false` 的 HTTP 断言。
