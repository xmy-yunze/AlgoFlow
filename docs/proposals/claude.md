# Claude 方案：AlgoFlow Java 后端 + LangChain4j AI 教练

> 已核实现状：数据在 `localStorage` 键 `algoflow:v1:learning`(结构 `{completedIds, legacyCompletedIds, sessions[]}`)和 `algoflow:v1:training-choice`;依赖只有 Vue + Vite;题库是静态 `src/data/problem-catalog.json`(id 形如 `LUOGU:P2249`,含 `topicIds/leafTopicIds/difficulty/focus/url`);备份格式 `schemaVersion:1, learning.version:1`,校验在 `src/lib/backupImport.js`;目前 34 项 `node --test` 测试。

## 1. 总体架构

```
Vue 前端(现有,不改本地逻辑)
  │  新增:「AI 教练」页 + src/lib/coachApi.js
  │  HTTPS JSON(POST /api/coach/*)
Spring Boot 3 (Java 17)
  ├─ CoachController
  ├─ CoachService:组装档案摘要 → 调用 AI Service
  ├─ LangChain4j AI Service + 工具方法(查统计/查题库)
  └─ 题库:启动时加载同一份 problem-catalog.json(内存)
模型:Gemini/OpenAI 兼容接口,密钥只放后端环境变量
```

关键决策:**第一版后端无状态、无数据库**。前端每次请求把本地训练档案(精简后)随请求发给后端,后端分析后返回。理由:期末阶段范围宁小;不破坏现有本地优先和 JSON 备份;不需要登录。云存储作为第二版。

数据流:前端读 localStorage sessions → `coachApi` 裁剪(去掉过长笔记、只保留最近 N 条)→ POST → 后端用 Java 代码先做确定性统计(错因频次、专题 AC 率、遗忘间隔),再把摘要+工具交给模型生成自然语言与结构化建议 → 前端展示,推荐题可一键进入题目。

## 2. 第一版范围

只做 3 件事:
1. **错因与薄弱专题分析**:输出薄弱专题 Top3、高频错因、依据(引用具体 problemId)。
2. **下一题推荐**:从题库里选 1~3 道,必须是题库真实存在的 id,附理由。
3. **7 天复习计划**:基于待复习(AC 但掌握<80 或借助提示/题解)和 WA/TLE 题生成每日任务。

明确不做:账号登录、云端档案同步/数据库、聊天式多轮对话、RAG/向量库、自动判题或抓取 OJ、改动现有页面逻辑与备份格式、流式输出(可选后置)。

## 3. 核心 API

| 方法 路径 | 入参 | 出参 |
|---|---|---|
| POST `/api/coach/analysis` | `{sessions:[Session], limit?}` | `{weakTopics:[{topicId,name,reason,evidenceProblemIds}], errorPatterns:[{type,count,advice}], summary}` |
| POST `/api/coach/recommend` | `{sessions, count?:1-3, topicId?}` | `{items:[{problemId,reason}]}` |
| POST `/api/coach/review-plan` | `{sessions, days?:7, minutesPerDay?}` | `{days:[{day,tasks:[{problemId,action,reason}]}]}` |
| GET `/api/health` | — | `{status, modelConfigured}` |

`Session` 字段与现有保持一致:`id, problemId, recordedAt, verdict, assistanceLevel, selfRating, masteryPercent, durationSeconds, errorTypes[], note`。出参里的 `problemId` 后端必须校验存在于题库,否则丢弃重试。

## 4. 数据模型与本地迁移

第一版:**无新表**,本地数据不迁移,`localStorage` 与 JSON 备份格式 `schemaVersion:1` 不变。

第二版(云同步,若做):`user(id)`、`training_session`(列与上面 Session 一一对应,主键沿用客户端 `id` 以便幂等)、`session_error_type(session_id, type)`、`coach_report(id,user_id,kind,payload_json,created_at)`。迁移复用现有备份导入规则:按 `id` 去重,同 id 不同内容保留本地(与 `planImport` 一致),前端一次性「上传备份」即可,不做双向实时同步。

## 5. LangChain4j 用法

- **AI Service**:接口 `CoachAssistant`,三个方法对应三个功能,`@SystemMessage` 写教练角色与输出约束,`@UserMessage` 模板接收后端预计算的摘要 JSON;返回类型直接声明为 Java record(结构化输出),避免手写解析。
- **工具方法(`@Tool`)**:`topicStats(topicId)` 返回该专题 AC/WA 与平均掌握;`searchProblems(topicId, difficulty, excludeIds)` 从题库检索候选;`problemInfo(id)`。推荐题必须经 `searchProblems` 获得,杜绝模型编造题目。
- **RAG:不用**。题库只有结构化元信息,用工具检索比向量检索更准;档案很小,直接放 prompt。若后续接入题解文章再考虑。
- 记忆:不做多轮 ChatMemory,三个功能都是单次调用。

## 6. 风险(3 点)

1. **模型编造题目/引用不存在的记录**:工具检索 + 出参 id 白名单校验 + 校验失败重试一次后降级为纯规则推荐(现有 `recommendations.js` 逻辑思路)。
2. **隐私与密钥**:训练笔记会发给第三方模型。密钥仅后端环境变量,不入仓库;前端可设置「不发送笔记」开关,默认裁剪笔记长度;CORS 只允许自己的前端域名。
3. **演示不稳(网络/限流/延迟)**:设超时与 mock 模式(`coach.mock=true` 返回固定样例),演示前预录一份真实结果;iPhone 访问需 HTTPS 与后端地址可达(局域网或部署),提前验证。

## 7. 工作量(一个人业余时间)

| 模块 | 估计 |
|---|---|
| Spring Boot 骨架 + 题库加载 + 统计计算 | 1 天 |
| LangChain4j 三个 AI 方法 + 工具 + 校验 | 2 天 |
| 前端 AI 教练页 + coachApi + 错误/加载态 | 2 天 |
| 联调、mock、部署/演示脚本、测试 | 1~2 天 |
| 合计 | 约 6~7 个工作日(业余约 2 周) |

分工建议:接口(第 3 节)定死后,Codex 写后端,我写前端并验收;后端代码由非作者审查。
