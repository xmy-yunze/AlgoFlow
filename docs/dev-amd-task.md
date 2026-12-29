# AlgoFlow AI 教练接入 AMD Token Factory 真模型

## 主体
AlgoFlow（个人算法训练应用）的 AI 教练后端已完成 mock 版并通过测试。本轮把 mock 换成真模型：通过 AMD Token Factory 的 OpenAI 兼容接口调用开源模型，生成薄弱分析、推荐下一题、7 天复习计划。用户只负责验收，不参与传话。

## 先读
- docs/ai-coach-decision.md（已拍板规格，接口与出参结构以它为准，不得改）
- docs/dev-report-backend.md（现有后端结构）
- backend/ 全部代码

## 接口事实（AMD 官方文档，已核实）
- Base URL: https://developer.amd.com.cn/radeon/api/v1
- OpenAI 兼容 Chat Completions；也支持 Anthropic Messages，本轮用 OpenAI 兼容即可
- API Key 以 rc- 开头，从环境变量 RADEON_API_KEY 读取，禁止硬编码、禁止写入任何文件、禁止打印日志
- 模型 ID 必须一字不差，默认 DeepSeek-V4.1-Flash，可通过环境变量 COACH_MODEL 覆盖；备选 Qwen4-35B-A3B
- 每个对话模型支持 tools 函数调用与 response_format json_object
- 所有模型都能接受的写法：一条 system 消息放在 messages[0]、角色名写 system（不要用 developer）；reasoning_effort 用 medium 或不传
- 免费试用服务：每日 pts 上限北京时间 0 点重置，超限返回 429；无 SLA，模型可能下线

## 任务
1. 在 backend/ 内接入真模型：用 LangChain4j 的 OpenAI 兼容模型（langchain4j-open-ai 或等价模块，按 1.17.2 版本核对依赖坐标；新增依赖走 Maven Central + 本机代理配置，不许切阿里云镜像）。
2. 配置全部走环境变量：RADEON_API_KEY（必填才启用真模型）、COACH_MODEL（默认 DeepSeek-V4.1-Flash）、COACH_BASE_URL（默认上面地址）。无 Key 或 COACH_MOCK=true 时保持现有 mock 行为。
3. 三个接口（analysis / recommend / review-plan）出参结构、路径、mode 字段不变；真模型成功 mode=AI，失败/超时/429/无 Key 自动降级现有规则逻辑 mode=RULE_FALLBACK，不许把异常抛给前端。
4. 统计事实仍由 Java 计算，模型只做解释与推荐；推荐题与计划题目必须从真实题库选并校验 problemId 存在，模型编的题一律丢弃并降级。
5. 超时控制：单次模型调用设合理超时（如 30s），不许无限等待。
6. health 接口如实反映 mock/modelConfigured 状态，不泄露 Key 任何信息。
7. 补测试：无 Key 走 mock、模型返回非法 JSON 时降级、推荐题校验拦截编造 problemId。测试不许真调 AMD 接口（用假的模型替身）。
8. 写 docs/dev/amd-integration-done.md：改了哪些文件、依赖新增、环境变量说明、测试是否实际跑过及结果、未验证项。

## 禁止
- 不改 src/ 前端、public/、manifest、图标
- 不改接口路径与出参结构
- 不把 Key 写进代码、配置、文档、日志
- 不切依赖镜像源
- 不动 AlgoFlow-爬虫/
