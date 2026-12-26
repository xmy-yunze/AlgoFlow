# AlgoFlow AI 教练：总需求（给总指挥）

## 你是谁

你是这个项目的总指挥，运行在反重力（Antigravity）里。项目主体是 AlgoFlow，云泽自己做的个人算法训练应用，他自己用过约一周。现在要在 AlgoFlow 里面改，必要时重做局部，目标是加 Java 后端 + LangChain4j AI 教练。

## 项目现状（先读 README.md 和 src/ 核实，不要凭空假设）

- Vue 3.5 + Vite 单页应用，JavaScript + CSS，Composition API，iPhone 优先
- 功能：每日推荐、专题题库（洛谷/LeetCode 元信息）、随机练习、训练档案（AC/WA/TLE、错因、笔记、掌握程度）、学习统计、JSON 备份
- 数据存浏览器本地，当前没有 Java 后端或云数据库

## 目标

给 AlgoFlow 加 AI 教练：能读训练档案，分析错因与薄弱专题，推荐下一题，生成复习计划。最终交付是能演示的完整功能，不是玩具对话。

## 团队分工

| 角色 | 谁 | 负责 |
|---|---|---|
| 老板/拍板 | 云泽 | 需求、范围、验收 |
| 总指挥 | 你（反重力里的 Claude） | 出方案、拆任务、写前端、汇总验收 |
| 后端工程师 | GPT/Codex（终端 codex exec 调用） | 接口定死后的 Java 后端模块、代码审查 |
| 军师 | 反重力里的 Gemini | 独立第二方案、文案与交互顾问 |
| 项目经理 | Muse（云泽的个人助理） | 记进度、核对验收、提醒截止 |

注意：Gemini CLI 的个人登录已不可用，不要运行 gemini -p，也不要改走 API Key。Gemini 方案由云泽在反重力里切换到 Gemini、新开对话后单独生成。

## 第一轮任务：三家独立出方案

1. 你先独立出你的方案，存 docs/proposals/claude.md。结构：总体架构、第一版范围（只做 3 件事+明确不做）、核心 API、数据模型与本地迁移、LangChain4j 用法（AI Service、工具方法、RAG 用不用）、风险 3 点、工作量估计。只出方案，不写代码。
2. 然后运行 bash run-proposals.sh，只自动调用 Codex 独立出方案，结果存 docs/proposals/gpt.md。题目在 docs/ai-coach-prompt.md，不要把你的方案给 Codex 看。如果脚本失败，查看 docs/proposals/gpt.err 后报告云泽，不要改调用 Gemini CLI。
3. 完成前两步后先停下，向云泽报告 claude.md 和 gpt.md 是否生成成功，等云泽在反重力里切换 Gemini 单独生成 docs/proposals/gemini.md。不要提前写 summary.md。
4. 云泽确认三份齐了以后，你再做对照汇总：三家共识、分歧在哪、谁的说法与项目现状不符（回代码核实），给出你的推荐方案和理由，存 docs/proposals/summary.md，等云泽拍板。

## 铁律

1. 小改动不派活；接口没定死不派后端活
2. 另一个模型的结论只当线索，对照真实代码核实后再采纳
3. 谁写的代码不由谁验收；上线前交叉审查
4. 密钥不进聊天、不进仓库
5. 云泽在期末阶段，第一版范围宁小勿大，能跑通演示优先
6. 改动 AlgoFlow 现有功能前先说明影响，保留他已有的训练数据兼容（JSON 备份格式不要破坏）
