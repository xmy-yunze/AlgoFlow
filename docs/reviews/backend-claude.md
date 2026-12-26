# AlgoFlow 后端（mock 版）审查报告

审查范围：`docs/ai-coach-decision.md`、`docs/dev-backend-task.md`、`docs/dev-report-backend.md`，以及 `backend/` 下的全部源码、配置和测试。只读审查，没有运行命令、编译或测试，所以下面关于"能否编译"和"有没有越界改动"的判断都只是静态推断。

---

## 1. 是否符合规格接口与规则口径

| 检查项 | 结论 | 依据 |
|---|---|---|
| 四个接口路径与方法 | ✅ 符合 | `CoachController`：`GET /api/health`，`POST /api/coach/analysis`、`/recommend`、`/review-plan` |
| 出参结构 | ✅ 基本符合 | `Analysis{mode,weakTopics[{topicId,name,reason,evidenceProblemIds,sampleSize}],errorPatterns[{type,count,advice}],summary}`、`Recommendation{mode,items[{problemId,kind,reason}]}`、`Plan{mode,days[{day,tasks[{problemId,action,reason,estimatedMinutes}]}]}`、health `{status,modelConfigured,mock}` 都与规格表一致 |
| mode 取值 | ✅ | 统一返回 `RULE_FALLBACK`，health 返回 `mock:true`，与任务书要求一致 |
| 完成状态看数组最后一条 | ✅ | `Statistics.from` 按数组顺序做 `latest.put` 覆盖，不读 recordedAt；legacy 只在 `!latest.containsKey(id)` 时兜底。测试里故意让日期倒序，覆盖到了这一点 |
| 待复习判定 | ✅ | 最新一条为 AC，且 `mastery() < 80` 或 `!INDEPENDENT` |
| 独立 AC 看历史 | ✅ | 遍历全部历史，只要有 AC+INDEPENDENT 就计入 |
| masteryPercent 缺省 = selfRating×20 | ✅ | `Session.mastery()` |
| Session 字段完整 | ✅ 字段齐全，⚠️ 校验过严 | 12 个字段都有，未知字段能容忍（`@JsonIgnoreProperties`，全局也设了 `fail-on-unknown-properties=false`）。但 verdict/assistanceLevel 用了正则白名单，source、recordedAt、selfRating 都是必填，与前端真实数据是否一致没有核对过（见第 5 节） |
| 推荐题是真实 id | ✅ | 候选只从 `catalog.all()` 中产生，结构上保证真实 |
| NEW 不在已完成集合 | ✅ | 只有"没有任何训练记录且不在 completed"的题才标 NEW；legacy 已完成的题不在待复习里，会被过滤掉 |
| 计划编排顺序 | ✅ | 排序为：未通过(0) → 待复习(1) → 其余(2)，同级内薄弱专题优先 |

补充一点理解偏差：开发报告把"先修未通过"理解成了"先修知识图谱"，而规格原意是"先修复未通过题"。好在实现本身是按正确语义做的，只需改一下报告的措辞。

## 2. 有没有越界改动禁止区域的迹象

- 代码层面没有越界迹象。`src/` 只被只读引用两处：`Catalog` 读取 `../src/data/problem-catalog.json`，`topic-names.json` 是从 `topics.js` 提取的名称快照，放在 `backend/` 资源目录里，属于任务书允许的做法。
- 没有发现写文件的逻辑，也没有复制题库。
- **流程有缺口**：报告自己承认没能创建独立分支（`.git` 没有写权限），目前直接在 main 工作区上，而且 main 上已经有多个未跟踪文件。规格要求"先确认 git 状态并开独立分支"，这一条没做到。由于我没有运行命令，无法用 `git status` / `git diff --stat` 确认 `src/`、`tests/`、`package.json` 等确实没被改动。**合并前必须人工执行一次这两条命令来确认。**

## 3. mock 是否真的无密钥可启动

- 从静态看可以：
  - 只依赖 `dev.langchain4j:langchain4j` 核心包，没有 Spring Boot starter，也没有任何模型提供方的依赖，不会自动装配模型客户端。
  - `CoachAiService` 没有被实例化，`CoachTools` 也不是 Bean。
  - 代码和配置都没有读取任何密钥。
- 启动的前提条件：
  - 必须从 `backend/` 目录启动，或者设置 `CATALOG_PATH`。题库文件缺失或为空时会直接启动失败（这一点设计合理）。
  - classpath 里必须有 `topic-names.json`，否则 `getResourceAsStream` 会返回 null，导致启动时抛异常。
- 规格写的是 `coach.mock=true` 配置开关，实际代码没有这个配置项，health 里的值是写死的。
- **最关键的问题：从来没有成功编译或运行过。** 没有 Gradle Wrapper；Spring Boot 3.5.16 和 LangChain4j 1.17.2 的依赖也没有解析过。"能无密钥启动"目前只是推断，没有经过验证。

## 4. 测试覆盖与明显 bug

**已覆盖：**
- 最后一条规则（含日期倒序）
- 待复习的边界值（79 / 80 两侧，以及 SOLUTION）
- 历史独立 AC
- 缺省掌握度
- 推荐 id 真实、NEW 排除单个已完成题
- 计划每天总时长不超预算
- 空 sessions
- HTTP 层：health、未知字段、空对象、`sessions:null`、空 Session、count 越界、`[null]`、坏 JSON、缺 minutesPerDay

**测试缺口：**
- NEW 不包含 legacy 已完成题（`request()` 里 legacy 固定传了 null）。
- 只有 WA 历史的题应标为 REDO 并排在最前，没有断言。
- "待复习题排在新题前"这一排序优先级没有测。
- topicId / difficulty 过滤，以及过滤后没有候选时返回空数组，没有测。
- 未知 problemId 返回 400、limit 越界，没有 HTTP 测试。
- review-plan 正常路径的 HTTP 测试、CORS 的预检请求测试都没有。
- NEW 的断言只排除了一个固定 id，没有按 `stats.completed()` 做全集校验。
- 最重要的一点：以上测试**全部没有跑过**。

**明显 bug 或缺陷：**
1. **未知 problemId 会让整个请求 400**（`CoachService.validate`）。只要前端档案里有一条记录的题已从题库删除或改名，三个接口就全部不可用。规格对未知 id 的要求是校验**出参**，并没有要求拒绝入参。
2. **weakTopics 会混入不薄弱的专题**：reason 为"当前样本未显示明显薄弱"、weakness 分数为 0 的专题也会进 Top3，不符合"Top3 薄弱专题"的语义。同一个原因导致推荐里的"薄弱专题新题优先"也会被稀释。
3. **计划时长分配不合理**：每题 `Math.min(25, remaining)`。比如 minutesPerDay=40，会排出 25 分钟加 15 分钟两题；minutesPerDay=10，就是每天一题 10 分钟。报告说"可分段继续"，但实际上同一题不会在第二天接着排，相当于被截断，估时失真。
4. **`CoachAiService` 返回的 record 里带着 mode 字段**。以后接入真模型时，mode 可能由模型自己填写，应改为服务端覆盖。目前不影响 mock，只是一个隐患。
5. **CORS 只允许 localhost**：手机经局域网 IP 访问时必须配置 `FRONTEND_ORIGINS`，这一点报告已经写明。代码层面没有问题。
6. **analysis 接口也接收 count/days/minutesPerDay，recommend 接口也接收 limit 等**：三个接口共用一个 `Request`，并且 `days` 必须等于 7，没有区分接口校验。影响很小。

## 5. 必须修的问题清单（按严重程度）

**P0（阻塞合并）**
1. 在可联网的本机执行 `gradle wrapper --gradle-version 8.14.8 && ./gradlew test && ./gradlew bootRun`，确认依赖能解析、能编译、测试全部通过、启动时不需要密钥，然后把实际结果补进报告，并提交 Wrapper。
2. 执行 `git status` / `git diff --stat`，确认 `src/`、`tests/`、`index.html`、`package.json`、`vite.config.js`、`vercel.json`、`README.md` 以及 `docs/` 下其他文件都没有改动，再把后端改动迁到独立分支。

**P1（合并前修复）**
3. 入参中的未知 problemId 改为忽略（同时在 summary 里提示"N 条记录对应题目不在题库"），不要返回 400。
4. 用前端真实的 Session 数据（包括 localStorage 中的旧数据和 schemaVersion:1 备份样例）核对校验规则：verdict、assistanceLevel 的全部取值；source、recordedAt、selfRating 在旧数据里是否可能缺失。如果有出入，要放宽校验或做兼容映射，避免真实档案被整体拒绝。
5. weakTopics 只保留 weakness>0 或"样本不足"的专题，不要输出"未显示明显薄弱"的条目；同时据此修正推荐中的薄弱专题优先逻辑。
6. 补齐测试：legacy 已完成题不出现在 NEW、WA 题标 REDO 且排第一、待复习题排在新题前、topic/difficulty 过滤、未知 id 的处理、review-plan 正常路径 HTTP 测试、CORS 预检；NEW 断言改为对 `completed` 做全集校验。

**P2（建议）**
7. 增加 `coach.mock` 配置项，health 中的 `mock` / `modelConfigured` 改为读取配置，与规格第 2 节保持一致。
8. 计划估时：一题的时间不够时，挪到下一天整题排，或者设置一个最小时长（例如 15 分钟），不要截断成很碎的时间片。
9. 以后接真模型时，mode 一律由服务端覆盖；按规格补上出参校验器、重试 1 次、25 秒超时、工具调用 ≤4 轮。
10. 按接口拆分请求 DTO（或用校验分组），让各接口只校验自己用到的字段。
11. 修正报告里对"先修未通过"的理解；接口示例要标注为"未经实际运行"，联调后替换成真实抓包结果。
