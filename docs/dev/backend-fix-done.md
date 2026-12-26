# 后端修复完成记录

日期：2026-12-26。范围：backend/、docs/dev-report-backend.md、本文件。无前端改动，无模型接入；接口路径与输出字段不变。CoachTools 仅删除失效的输入校验调用，候选容量未调整，DTO 未拆分。

| 清单 | 对应审查条目 | 修改 | 新增测试 |
|---|---|---|---|
| 1 | Gemini §4.2-1、§5 P0-2 | legacy null/未知 ID 在服务入口过滤，summary 提示数量；Statistics 防御 null，不污染 completed | cleanedInputAndBlankFilters、unknownAndNullLegacyAreIgnored |
| 2 | Claude §4 bug-1、§5 P1-3 | 三接口过滤未知 problemId；分析提示 N 条记录不在题库，证据和统计仅用有效记录；出参继续来自真实题库 | 同上，断言忽略数量及推荐/计划与清洗后相同 |
| 3 | Gemini §4.2-2、§5 P1-4 | null/空白 topicId、difficulty 均不过滤 | cleanedInputAndBlankFilters；三接口完整 Session HTTP 请求携带空字符串 |
| 4 | Claude §5 P1-5；Gemini §4.2-3、§5 P1-5 | 只保留当前未完成/待复习或不足三条样本专题；理由依据同一当前状态，推荐加权仅取过滤后的专题 | masteredTopicsExcludedAndCurrentFailureExplained |
| 5 | Claude §5 P2-8；Gemini §4.2-4、§5 P1-6 | 当天已有任务且余数不足 15 分钟即停止，余数留空 | plansDoNotAddTinyRemainderTasks：预算 15/26/30/40/51/60，检查下限与总预算 |
| 6 | Gemini §4.2-5、§5 P1-8 | http/https 127.0.0.1 任意端口，允许 Content-Type、Accept | loopbackCorsPreflight：两种协议、不同端口、两种请求头 |
| 7 | Gemini §4.2-7、§5 P2-11 | 五类中文错因分别建议；NEW 按专题命中与样本量区分理由；报告错因改中文 | 完整 Session HTTP 测试使用中文错因；chineseAdviceAndHealthConfiguration 断言五类建议不同 |
| 8 | Claude §5 P2-7；Gemini §5 P2-11 | properties 声明 mock/model-configured，health 注入配置；无模型探测/调用 | 原 health 默认值 HTTP 测试；chineseAdviceAndHealthConfiguration 断言非默认配置 |
| 9 | Claude §5 P1-6；Gemini §4.1、§5 P1-7 | 补单测与三接口完整 12 字段 Session 的 HTTP 200、legacy null/未知、CORS 预检 | CoachTest、CoachHttpTest |

实际验证：已尝试缓存 Gradle 8.14.8 执行 `gradle test`，退出码 1，原生库 libnative-platform.dylib 加载失败，未进入编译。申请沙箱外运行被拒绝（approval request failed）。上述所有新增测试均已编写但未实际跑过，不能声明通过；未完成启动验证或生成 Wrapper。git diff --stat 无已跟踪文件差异，backend 和文档原本为未跟踪文件，因此不能据此代替编译验证。
