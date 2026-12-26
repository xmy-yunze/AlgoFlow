#!/bin/bash
# 前端轮：Claude 写 AI 教练页，Codex + Gemini 并行审查。已有产物跳过。
set -u
cd "$(dirname "$0")" || exit 1
mkdir -p docs/dev docs/reviews
AGY="$(command -v agy || echo "$HOME/.local/bin/agy")"
MODELS="$("$AGY" models 2>/dev/null)"
CLAUDE_MODEL="${CLAUDE_MODEL:-$(echo "$MODELS" | grep -i claude | head -1 | awk '{print $1}')}"
GEMINI_MODEL="${GEMINI_MODEL:-$(echo "$MODELS" | grep -i gemini | grep -iv flash | grep -iv orchestrator | head -1 | awk '{print $1}')}"
echo "Claude 模型：$CLAUDE_MODEL" > docs/dev/models-frontend.txt
echo "Gemini 模型：$GEMINI_MODEL" >> docs/dev/models-frontend.txt
echo "GPT 模型：Codex 默认模型" >> docs/dev/models-frontend.txt

heartbeat() { # $1=标签 $2=pid $3..=观察文件
  local label="$1" pid="$2"; shift 2; local t=0
  while kill -0 "$pid" 2>/dev/null; do
    sleep 15; t=$((t+15)); local sizes=""
    for f in "$@"; do sizes="$sizes $(basename "$f")=$(stat -f%z "$f" 2>/dev/null || echo 0)B"; done
    echo "[$label] 已运行 ${t}s$sizes"
  done
}

if [ -s docs/dev/frontend-done.md ]; then
  echo "前端开发报告已存在，跳过 Claude 开发阶段"
else
  echo "=== 阶段1：Claude 写前端 ==="
  "$AGY" --model "$CLAUDE_MODEL" --print-timeout 30m -p "你在 AlgoFlow 项目根目录工作。读 docs/dev-frontend-task.md 并严格按它完成前端开发：直接修改/新建文件（src/lib/coachApi.js、src/pages/ 下的 AI 教练页、src/App.vue 最小导航改动、src/style.css），最后写 docs/dev/frontend-done.md。红线：不改 localStorage 结构与备份格式、不改 backend/、不引入新依赖、不写密钥。完成后只输出一段简短总结。" > docs/dev/frontend-claude.log 2>&1 &
  PID=$!; heartbeat "Claude开发" "$PID" docs/dev/frontend-done.md docs/dev/frontend-claude.log; wait "$PID"
  echo "Claude 开发结束，报告大小：$(stat -f%z docs/dev/frontend-done.md 2>/dev/null || echo 0)B"
fi

echo "=== 阶段2：Codex + Gemini 并行审查（只读） ==="
REVIEW_PROMPT="只读审查 AlgoFlow 前端轮：读 docs/dev-frontend-task.md、docs/ai-coach-decision.md、docs/dev/frontend-done.md，以及 src/lib/coachApi.js、src/pages/ 下新增的 AI 教练页、src/App.vue 与 src/style.css 的相关改动。核对：请求体字段与后端契约是否一致、笔记截断与不发送开关、防重复提交与错误重试、mode=RULE_FALLBACK 是否明示规则版、空档案空状态、是否越界改了现有逻辑/localStorage/备份格式/backend。不要修改任何文件，只输出 Markdown 审查报告：结论、逐条核对、必须再修清单（P0/P1/P2）。"
PIDS=""
if [ -s docs/reviews/frontend-codex.md ]; then echo "Codex 审查已存在，跳过"; else
  codex exec --sandbox read-only --skip-git-repo-check "$REVIEW_PROMPT" > docs/reviews/frontend-codex.md 2>docs/reviews/frontend-codex.err & PIDS="$PIDS $!"
fi
if [ -s docs/reviews/frontend-gemini.md ]; then echo "Gemini 审查已存在，跳过"; else
  "$AGY" --model "$GEMINI_MODEL" --print-timeout 20m -p "$REVIEW_PROMPT" > docs/reviews/frontend-gemini.md 2>docs/reviews/frontend-gemini.err & PIDS="$PIDS $!"
fi
for p in $PIDS; do heartbeat "审查" "$p" docs/reviews/frontend-codex.md docs/reviews/frontend-gemini.md & done
for p in $PIDS; do wait "$p"; done
kill %1 %2 2>/dev/null
echo "全部完成。开发报告 docs/dev/frontend-done.md，审查 docs/reviews/frontend-codex.md 与 frontend-gemini.md"
