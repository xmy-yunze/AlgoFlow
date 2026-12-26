#!/bin/bash
set -u
cd "$(dirname "$0")" || exit 1
mkdir -p docs/dev docs/reviews
AGY="$(command -v agy || echo "$HOME/.local/bin/agy")"
MODELS="$("$AGY" models 2>/dev/null)"
CLAUDE_MODEL="${CLAUDE_MODEL:-$(echo "$MODELS" | grep -i claude | head -1 | awk '{print $1}')}"
GEMINI_MODEL="${GEMINI_MODEL:-$(echo "$MODELS" | grep -i gemini | grep -iv flash | grep -iv orchestrator | head -1 | awk '{print $1}')}"
heartbeat(){ local label="$1" pid="$2"; shift 2; local t=0; while kill -0 "$pid" 2>/dev/null; do sleep 15; t=$((t+15)); local s=""; for f in "$@"; do s="$s $(basename "$f")=$(stat -f%z "$f" 2>/dev/null || echo 0)B"; done; echo "[$label] 已运行 ${t}s$s"; done; }
if [ -s docs/dev/frontend-fix-done.md ]; then echo "修复报告已存在，跳过开发"; else
  echo "=== Claude 修复前端 P1 ==="
  "$AGY" --model "$CLAUDE_MODEL" --print-timeout 30m -p "你在 AlgoFlow 项目根目录。读 docs/dev-frontend-fix-task.md 并严格按它修复，直接改文件，最后写 docs/dev/frontend-fix-done.md。只修清单内问题，不改 localStorage/备份格式/backend/现有逻辑，不加依赖。完成后输出简短总结。" > docs/dev/frontend-fix-claude.log 2>&1 &
  PID=$!; heartbeat "Claude修复" "$PID" docs/dev/frontend-fix-done.md; wait "$PID"
fi
echo "=== Codex + Gemini 复审（只读） ==="
PROMPT="只读复审 AlgoFlow 前端修复：读 docs/dev-frontend-fix-task.md、docs/dev/frontend-fix-done.md 与 src/lib/coachApi.js、src/pages/CoachPage.vue、src/App.vue、src/style.css 相关改动，逐条核对 5 项是否真修好、有无越界。不要改文件，只输出 Markdown：结论、逐条核对、必须再修清单。"
PIDS=""
if [ -s docs/reviews/frontend-fix-codex.md ]; then echo "Codex 复审已存在，跳过"; else codex exec --sandbox read-only --skip-git-repo-check "$PROMPT" > docs/reviews/frontend-fix-codex.md 2>docs/reviews/frontend-fix-codex.err & PIDS="$PIDS $!"; fi
if [ -s docs/reviews/frontend-fix-gemini.md ]; then echo "Gemini 复审已存在，跳过"; else "$AGY" --model "$GEMINI_MODEL" --print-timeout 20m -p "$PROMPT" > docs/reviews/frontend-fix-gemini.md 2>docs/reviews/frontend-fix-gemini.err & PIDS="$PIDS $!"; fi
for p in $PIDS; do wait "$p"; done
echo "全部完成。修复报告 docs/dev/frontend-fix-done.md，复审 docs/reviews/frontend-fix-codex.md 与 frontend-fix-gemini.md"
