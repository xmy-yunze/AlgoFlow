# AlgoFlow AMD 接入代码审查报告

**范围**：我读了 `docs/dev-amd-task.md`、`docs/ai-coach-decision.md`、`docs/dev/amd-integration-done.md`，以及 `backend/` 下的 `build.gradle`、`application.properties`、`CoachModel`、`CoachAiService`、`CoachController`、`CoachService`、`CoachTools`、`CoachModelTest`、`CoachHttpTest`。本次只读审查，没有修改文件，也没有运行命令，所以 git diff 和测试结果都没有实际核对。

`CoachTest` 和 `Models`、`Catalog`、`Statistics` 我没有逐行读。这一点影响第 3、7 条的结论：交付文档说已更新的健康检查测试我没核对，第 3 条还默认了 `catalog.get` 遇到不存在的 id 返回 null。

---

## 1) Key 只走环境变量，没有硬编码或日志泄露 — **通过**

- `CoachModel` 构造函数用 `@Value("${RADEON_API_KEY:}")` 读 Key，默认值为空。`application.properties` 里没有 Key，也没有任何 `rc-` 开头的字面量。
- 客户端设置了 `logRequests(false)` 和 `logResponses(false)`。模型调用失败、超时、客户端构建失败这几处 catch 都不打日志，也不把异常往外抛。`server.error.include-stacktrace=never` 和 `include-message=never` 都已设置。
- `/api/health` 只返回两个布尔值，不暴露 Key 的长度、前缀或其他信息。
- 交付文档只写了变量名，没有写 Key 的值。
- 一个小问题：`@Value("${RADEON_API_KEY:}")` 除了环境变量，也会读 JVM 系统属性和配置文件里的同名项。这符合 Spring 的惯例，可以接受，但严格说不只是"环境变量"。

## 2) 无 Key、超时、429、非法 JSON 都降级为 RULE_FALLBACK，不抛给前端 — **通过**

- **无 Key 或 COACH_MOCK=true**：`model == null`，`generate()` 直接返回规则结果。
- **模型调用过程中出错**：每次尝试的 `catch (Exception)` 会接住所有异常。`require` 抛出的 `IllegalArgumentException`，以及模型字段为 null 导致的 NPE，都会触发一次重试，再失败就返回规则结果。
- **超时**：整个模型阶段的总期限是 13 秒（`future.get(deadline…)`），单次 HTTP 超时是 25 秒，SDK 自动重试设为 0。
- **其他异常**：`TimeoutException`、`ExecutionException`、`RejectedExecutionException`、`InterruptedException` 都会降级，线程中断标记也会恢复。
- **客户端构建失败**：`client()` 失败时返回 null，等同于 mock。

几点观察，不影响结论：
- `future.cancel(true)` 不一定能中断阻塞中的 HTTP 读取，最长要等 25 秒的 HTTP 超时才结束。线程池最多 4 个线程，后端卡住时可能被占满，之后的请求会立刻降级。这是安全的，但真模型的成功率会下降。
- 遇到 429 时，应用层仍会重试一次。在免费额度已经用完的情况下，这次重试注定失败，白白多打一次接口。建议识别出 429 后直接降级，不再重试。
- 交付文档对"25 秒单次超时 + 13 秒总预算"的说明和代码一致。规格写的"单次 25 秒"仍然成立，只是被总预算截短了。

## 3) 推荐题和计划题校验真实题库 problemId — **通过**

- **推荐**：`validate()` 要求模型选的题都在规则候选池前 15 个里，题库里能查到，不重复，数量和规则结果一致，理由不能为空。题目类型（NEW / REDO）由 Java 根据候选池决定，模型不能改。候选池本身已经排除了已完成且不需要复习的题，所以 NEW 题不会出现在已完成集合里。
- **计划**：模型只能在规则计划已有的题里重新排列，数量要相等、不能重复。每个时段还要求替换前后的题属于同一类（都是待复习，或者都有/都没有训练记录）。只要有一题不合格，整份结果丢弃。
- **分析**：专题 id、证据 problemId、样本量都直接沿用 Java 的计算结果，模型只追加文字。

剩余风险（建议改进）：
- 模型生成的文字（reason、advice、summary）里可能夹带编造的题号，目前只靠提示词约束，没有做检测。
- `plan()` 里的 `Statistics.from(request.sessions(), …)` 用的是没有过滤过的原始请求，而规则层用的是 `clean()` 过滤后的数据，两边口径不一致。目前影响有限，但建议统一。

## 4) 接口路径和出参结构没有改动 — **通过**

- 四个路径（`/api/health`、`/api/coach/analysis`、`/api/coach/recommend`、`/api/coach/review-plan`）没变，返回的仍是原来的 `Analysis`、`Recommendation`、`Plan`、健康检查 Map，mode 只会是 AI 或 RULE_FALLBACK。
- 计划在 AI 模式下仍是 7 天，每条任务的 `action` 和 `estimatedMinutes` 沿用规则结果。

## 5) 是否越界改了 src/、public/、manifest — **无法核实（部分）**

- 本次不能运行 git，所以没法看 diff。从代码看，后端只读取 `../src/data/problem-catalog.json`，没有写操作。交付文档声明没有改前端、题库和 PWA 资源。
- 合并前请在仓库根目录执行 `git diff --stat main...codex/amd-coach -- src public` 确认（manifest 一般在 `public/` 下）。

## 6) 新增依赖坐标、版本和镜像源 — **通过**

- 新增的 `dev.langchain4j:langchain4j-open-ai:1.17.2` 和原有的 `langchain4j:1.17.2` 版本一致，坐标正确。
- `repositories` 只有 `mavenCentral()`，没有切到阿里云或其他镜像。
- 小建议：可以引入 `langchain4j-bom` 统一管理版本，以后不容易出现版本不一致。

## 7) 测试是否覆盖降级与校验，是否真调了外部接口 — **通过（有小瑕疵）**

已覆盖的场景：
- 无 Key（`CoachHttpTest` 里 `RADEON_API_KEY=` 置空，三个接口都返回 RULE_FALLBACK）
- 强制 mock 时不发起任何调用
- 非法 JSON，以及 JSON 后面带多余内容
- 编造的 problemId、已完成的题
- 计划里出现编造题号或重复题号时整份丢弃
- 429 最多调用 2 次
- 模型不响应时在 13 秒左右降级
- AI 成功时：请求里 system 在第一条、开启了 json_object、笔记内容没有发出去

替身方案：用 `127.0.0.1` 上随机端口的 `HttpServer` 模拟模型接口，Key 是随机 UUID，没有调用 AMD。

小瑕疵：
- 不响应的测试断言耗时在 12–15 秒之间，CI 机器慢时可能偶尔失败。另外这个测试本身要跑约 13 秒，拖慢整体测试。
- 交付文档说 21 项测试全部通过，本次没有实际运行验证。

---

## 必须修复的问题

没有阻塞合并的缺陷。合并前必须做的是：

1. **跑 git diff 确认没有越界**：确认 `src/`、`public/`、manifest、图标和 `AlgoFlow-爬虫/` 都没有改动（第 5 条）。
2. **重新跑一遍测试**：在 `backend/` 下执行 `env -u RADEON_API_KEY ./gradlew clean build`，确认 21 项全部通过（第 7 条）。

## 建议修复（不阻塞）

1. 识别出 429 后直接降级，不再重试，省下当天的免费额度。
2. 检测模型文字里是否出现题库题号的格式，出现不在题库的题号就当校验失败处理。
3. `plan()` 的统计改为基于 `clean()` 过滤后的请求，和规则层保持一致。
4. 放宽不响应测试的耗时上限，或者把模型阶段的总期限改成可注入参数，缩短测试时间、减少偶发失败。
5. 线程池被卡住的 HTTP 请求占满时，记录一个不含任何请求内容的计数指标，方便以后排查。
