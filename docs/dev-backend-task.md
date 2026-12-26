# 第二轮开发任务：Codex 写后端（mock 版）

你是后端工程师。先完整阅读 docs/ai-coach-decision.md（已拍板规格）和 README.md，再动手。云泽已决定：先用 mock 跑通，真模型以后再接。

## 硬约束

- 只允许新建/修改 backend/ 目录和 docs/dev-report-backend.md。
- 禁止修改 src/、tests/、index.html、package.json、vite.config.js、vercel.json、README.md 和 docs/ 下其他文件。
- 不接真模型、不需要任何 API 密钥；mock 为默认模式，响应 mode 标注 RULE_FALLBACK 或 MOCK 时须与规格一致（规格 mode 取值 AI / RULE_FALLBACK，mock 用 RULE_FALLBACK 并在 health 里 mock:true 明示）。
- 不做登录、数据库、云同步、RAG、聊天。

## 要交付的 backend/

- Spring Boot 3 + Java 17 + Gradle 项目，含 Gradle Wrapper（生成不了就说明原因并给出本机 gradle 运行方式）。
- 接口严格按规格第 3 节：POST /api/coach/analysis、POST /api/coach/recommend、POST /api/coach/review-plan、GET /api/health。
- Session 字段完整接收：id, problemId, recordedAt, verdict, source, assistanceLevel, selfRating, masteryPercent, durationSeconds, errorTypes[], note, updatedAt（可选）。未知字段容忍，不报错。
- 确定性统计层按规格第 4 节规则口径实现：完成状态看数组最后一条、不按 recordedAt 排序；待复习 = 最新 AC 且 masteryPercent<80 或 assistanceLevel!=INDEPENDENT；独立 AC 看历史；masteryPercent 缺省 = selfRating×20。
- 题库启动时加载 ../src/data/problem-catalog.json（路径可通过环境变量 CATALOG_PATH 覆盖），只读使用，不复制一份题库进仓库。专题名：先看 src/data/topics.js 结构，能低成本提取 id→name 映射就提取为 backend 资源并注明来源；不能就 name 回退为 topicId 并在报告里说明。
- mock 教练：用规则生成分析/推荐/7 天计划，推荐题必须来自题库真实 id，NEW 题不在已完成集合，计划任务引用真实题目；样本不足时明确提示证据不足。
- LangChain4j：引入依赖并留好 AI Service 接口与只读 @Tool 骨架（查专题统计、查候选题、查题目信息），但 mock 模式下不调用真模型、不要求密钥即可启动。依赖版本选与 Spring Boot 3 / Java 17 兼容的稳定版，在报告里写明版本号和依据；不确定就宁可只留接口层并说明，不要编造版本。
- CORS：允许本地开发来源（localhost 任意端口）和配置项指定的前端域名。
- 输入校验：sessions 为空、字段缺失、count 越界等返回明确错误或空结果，不抛 500 堆栈给前端。

## 测试与报告

- 写后端单元测试覆盖：完成状态最后一条规则、待复习判定、独立 AC、masteryPercent 缺省、推荐题 id 真实且 NEW 不在已完成集合、空 sessions。
- 能运行测试就运行并把结果写进报告；因沙箱/网络跑不了就如实写明卡在哪、用户本机该运行什么命令验证。
- docs/dev-report-backend.md 写清：做了什么、文件清单、接口示例（请求/响应 JSON）、如何本机启动与测试、未完成/风险、给前端联调的注意事项。

完成后只输出简短总结，不要把全部代码贴到终端输出里。
