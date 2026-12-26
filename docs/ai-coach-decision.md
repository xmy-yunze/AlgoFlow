# AlgoFlow AI 教练：第一版决策与开发规格（已拍板）

决策日期：2026-12-26。云泽选定 **A 路线：无状态小版**。依据：docs/proposals/claude.md、gpt.md、gemini.md、summary.md。

## 1. 第一版只做 3 件事

1. **薄弱专题与错因分析**：Top3 薄弱专题、高频错因，每条引用真实 problemId 和样本量；样本不足明确提示；区分“练得少 / 反复失败 / AC 但依赖题解”。
2. **推荐下一题**：1～3 道，只能从后端过滤出的真实候选里选，标注 NEW / REDO 并附理由，可一键进入题目详情。
3. **7 天复习计划**：输入每天可用分钟数，按“先修未通过 → 巩固待复习 → 补薄弱新题”编排，每条引用真实题目。

明确不做：账号登录、注册、数据库、云同步、多轮聊天、单题 AI 复盘、RAG/向量库、OJ 判题与抓取、流式输出、推送、离线同步、模型自动修改训练设置或档案。

## 2. 架构（定死）

```text
Vue 前端（现有逻辑不动，新增 AI 教练页 + src/lib/coachApi.js）
  │ HTTPS JSON，请求携带精简后的训练档案
Spring Boot 3 + Java 17 + Gradle（新建 backend/ 目录，无状态、无数据库）
  ├─ CoachController：3 个接口 + 健康检查
  ├─ 确定性统计层：Java 计算完成状态、待复习、错因频次、专题统计
  ├─ LangChain4j AI Service：结构化输出（Java record），无 ChatMemory
  ├─ 只读 @Tool：查专题统计、查候选题、查题目信息
  └─ 题库：启动时加载同一份 problem-catalog.json 与专题树（内存）
模型：OpenAI 兼容接口，密钥只放后端环境变量，不进仓库、不进聊天
```

- 前端默认截断笔记（每条摘录 ≤200 字），提供“不发送笔记”开关。
- 笔记按不可信数据处理，不能充当系统指令（防提示注入）。
- 工具调用 ≤4 轮，单次超时 25 秒；前端点击后禁用按钮防重复提交。
- 保留 mock 模式（coach.mock=true 返回固定样例），无密钥也能演示和联调。
- 模型失败或校验失败重试 1 次，仍失败降级为规则推荐，响应标注 mode。

## 3. 接口（定死，前后端按此并行开发）

| 方法 路径 | 入参 | 出参 |
|---|---|---|
| POST /api/coach/analysis | {sessions:[Session], limit?} | {mode, weakTopics:[{topicId,name,reason,evidenceProblemIds,sampleSize}], errorPatterns:[{type,count,advice}], summary} |
| POST /api/coach/recommend | {sessions, count?:1-3, topicId?, difficulty?} | {mode, items:[{problemId,kind:NEW\|REDO,reason}]} |
| POST /api/coach/review-plan | {sessions, days?:7, minutesPerDay} | {mode, days:[{day,tasks:[{problemId,action,reason,estimatedMinutes}]}]} |
| GET /api/health | — | {status, modelConfigured, mock} |

mode 取值：AI / RULE_FALLBACK，前端必须明示。

Session 字段与现有前端完全一致，不得丢字段：
id, problemId, recordedAt, verdict, source, assistanceLevel, selfRating, masteryPercent, durationSeconds, errorTypes[], note, updatedAt（可选）。

出参所有 problemId 后端必须校验存在于题库；NEW 题不得在已完成集合里；校验不过丢弃并重试一次，仍不过降级规则推荐。

## 4. 规则口径（按 summary.md 修正版，不得按错误说法实现）

- 完成状态：看每道题在 sessions 数组中的**最后一条记录**，不按 recordedAt 排序；只有该题完全没有训练记录时才用 legacyCompletedIds 兜底。
- 待复习：最新一次 AC，且 masteryPercent < 80 或 assistanceLevel != INDEPENDENT。
- 独立 AC：历史上有过一次独立完成 AC 即算。
- masteryPercent 缺省 = selfRating × 20。
- 不修改 localStorage 结构，不修改 schemaVersion:1 备份格式，不改现有推荐/记录/统计逻辑。

## 5. 分工与顺序

| 角色 | 负责 |
|---|---|
| Codex | backend/ 全部：Spring Boot 骨架、统计层、LangChain4j AI Service 与工具、校验与降级、后端测试 |
| Claude（反重力） | 前端 AI 教练页、coachApi.js、加载/错误态、mock 联调 |
| Gemini | 文案与交互审查、边界情况清单 |
| Muse | 调度脚本、盯进度、对照本规格验收、汇总给云泽拍板 |
| 云泽 | 需求、范围、验收；提供模型 API 密钥时只放本机环境变量 |

顺序：接口已定死，后端与前端可并行；谁写的代码不由谁验收，合并前交叉审查；改动前先确认 git 状态并开独立分支，不直接动现有功能。

## 6. 验收标准

1. mock 模式下三接口可跑通，前端能完整展示分析、推荐、7 天计划。
2. 真模型模式下推荐题全部是题库真实 id，NEW 题不在已完成集合。
3. 模型不可用时自动降级规则推荐且界面明示 mode。
4. 现有前端测试仍通过，本地档案与 JSON 备份格式未变。
5. iPhone 上能打开 AI 教练页并完成一次真实分析（后端地址可达、HTTPS 或局域网方案提前验证）。

## 7. 待云泽决定

- 真模型用哪家 API（DeepSeek / Gemini / 其他 OpenAI 兼容），或先只用 mock 跑通。密钥只放本机环境变量，不发聊天、不进仓库。
- 后端部署方式（本机局域网演示 / 云服务器），影响 iPhone 访问方式。
