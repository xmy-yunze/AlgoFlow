# 后端修复轮任务（Codex）

先读 docs/ai-coach-decision.md、docs/dev-report-backend.md、docs/reviews/backend-claude.md、docs/reviews/backend-gemini.md。只允许修改 backend/ 和 docs/dev-report-backend.md，禁止改 src/ 等前端文件。修完更新开发报告，写清每条对应哪份审查的哪一条。

## 必须修（P0/P1 合并）

1. legacyCompletedIds 含 null 不能 500：元素加 @NotBlank 或过滤 null；未知 legacy id 过滤并在 summary 提示，不污染 completed。
2. 入参未知 problemId 不要整请求 400：忽略该条记录并在 summary 提示 N 条不在题库；出参校验保持。
3. topicId/difficulty 空字符串 "" 按未筛选处理（前端用空字符串表示全部）。
4. weakTopics 只保留真正薄弱（weakness>0）或样本不足专题；reason 与排序口径一致，不出现排第一却说未显示明显薄弱；推荐薄弱加权只用过滤后的专题。
5. 7 天计划不产生 1~5 分钟碎片：剩余 <15 分钟且当天已有任务时不再塞新题，余数合并给当天已有任务或留空。
6. CORS 放行 127.0.0.1 任意端口，allowedHeaders 至少含 Content-Type、Accept。
7. 错因建议按前端 5 类中文错因（思路错误、边界错误、代码实现错误、复杂度超时、知识点不熟悉）区分文案；报告示例错因值改中文与前端一致。NEW 题 reason 按是否命中薄弱专题/样本是否充足区分。
8. coach.mock 配置项落到 application.properties，health 的 mock/modelConfigured 读配置不写死。
9. 补测试：legacy null、未知 problemId 忽略、空字符串筛选、weakTopics 不含非薄弱、计划无碎片时长、三接口完整 Session 的 200 HTTP 测试、CORS 预检 127.0.0.1。

## 不要做

不接真模型、不改接口路径与出参结构、不动前端。CoachTools 候选容量、DTO 拆分留到接真模型前，本轮不做。

## 验证

能跑测试就跑并写结果；沙箱跑不了 Gradle 就如实写明，不要声称通过。
