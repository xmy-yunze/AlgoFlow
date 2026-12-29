# AlgoFlow AI 教练接入 AMD Token Factory

2026-12-29，分支 `codex/amd-coach`。三个 POST 接口和健康检查的路径、请求及响应结构不变。未改前端、题库、PWA 资源或爬虫。

## 变更文件

- `backend/build.gradle` 新增 `dev.langchain4j:langchain4j-open-ai:1.17.2`，与原有 LangChain4j 同版。Gradle 通过原有本机代理和 Maven Central 成功解析依赖，未改仓库或代理。
- `backend/src/main/resources/application.properties` 配置模型名、地址和强制 mock 开关，移除手动声明配置状态的开关。
- `backend/src/main/java/cn/algoflow/coach/` 下新增 `CoachModel.java`，负责客户端、请求级只读工具、超时、重试、JSON 解析、校验和降级。修改 `CoachAiService.java` 定义三个任务的提示及内部 JSON 格式，`CoachController.java` 接入模型并返回实际配置状态，`CoachService.java` 提取共享的规则推荐逻辑。
- `backend/src/test/java/cn/algoflow/coach/` 下新增 `CoachModelTest.java`，以本机随机端口 HTTP 服务替代 AMD。修改 `CoachHttpTest.java` 固定无密钥场景，`CoachTest.java` 更新健康检查测试。
- 本记录为 `docs/dev/amd-integration-done.md`。

## 运行配置

在后端进程环境中配置变量后，从 `backend/` 执行 `./gradlew bootRun`。只向可信的模型服务发送请求，地址覆盖会改变接收认证信息和训练统计的服务。

| 环境变量 | 默认值与行为 |
| --- | --- |
| `RADEON_API_KEY` | 缺失或空白时自动 mock。仅在后端运行环境提供，禁止写入文件或日志 |
| `COACH_MOCK` | 默认 false，true 时即使已配置密钥也强制 mock |
| `COACH_MODEL` | 默认 `DeepSeek-V4.1-Flash`，可改为 `Qwen4-35B-A3B` |
| `COACH_BASE_URL` | 默认 `https://developer.amd.com.cn/radeon/api/v1`，客户端追加 Chat Completions 路径 |

`GET /api/health` 中 `modelConfigured` 表示密钥非空，`mock` 表示当前没有启用模型客户端。强制 mock 且已配置时两者均为 true。健康检查不请求上游，不验证凭据、额度或模型在线状态。旧变量 `COACH_MODEL_CONFIGURED` 不再生效。

## 生成与降级

- 使用 OpenAI 兼容 Chat Completions，首条为 system，启用 json_object，不指定 reasoning_effort。无对话记忆，不发送原始训练笔记。按请求装配已有只读工具，每次尝试最多四轮工具调用。
- Java 保留专题、样本、证据、错因频次和样本不足提示。模型只补充分析和建议。推荐从规则排序前 15 个候选中选择，NEW / REDO 由 Java 决定。计划由 Java 固定七天、时间预算和每个时段的优先级，模型可在同一优先级内调换题序并给出练习目标。
- 所有选题均检查题库存在性、候选资格、数量与重复。任一无效则舍弃整次结果。模型成功返回 AI，未启用、无候选或失败时返回 RULE_FALLBACK。上游异常和响应不写日志、不返回前端。
- 单次 HTTP 超时 25 秒。前端已有 15 秒超时，因此整个模型阶段最多等待 13 秒，含一次重试。SDK 自动重试关闭，剩余时间允许时应用层对调用或校验失败重试一次。并发上限为 4，超时或满载直接使用规则结果。

## 实测与未验证项

- Java 17、Gradle Wrapper 8.14.8。在 backend 下执行 `env -u RADEON_API_KEY ./gradlew clean build` 成功，21 项通过，0 失败、0 跳过，含 9 项规则、5 项 MockMvc 和 7 项本地模型替身测试。
- 已覆盖无密钥、强制 mock、三接口 AI 成功、请求角色和 JSON 模式、非法 JSON、重试恢复、虚构题号、已完成题、重复计划题、429 与服务无响应。无响应测试约 13.1 秒返回规则结果。
- 根目录执行 `node --test tests/*.test.js`，36 项全部通过。
- 未向 AMD 发出真实请求。真实鉴权、模型可用性、额度、生成质量和线上耗时未验证。大预算长计划可能超时降级。未验证手机或部署环境端到端访问。
