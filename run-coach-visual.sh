#!/bin/bash
set -u
cd "$(dirname "$0")" || exit 1
mkdir -p docs/dev docs/reviews
AGY="$(command -v agy || echo "$HOME/.local/bin/agy")"
MODELS="$("$AGY" models 2>/dev/null)"
CLAUDE_MODEL="${CLAUDE_MODEL:-$(echo "$MODELS" | grep -i claude | head -1 | awk '{print $1}')}"
GEMINI_MODEL="${GEMINI_MODEL:-$(echo "$MODELS" | grep -i gemini | grep -iv flash | grep -iv orchestrator | head -1 | awk '{print $1}')}"
heartbeat(){ local label="$1" pid="$2"; shift 2; local t=0; while kill -0 "$pid" 2>/dev/null; do sleep 15; t=$((t+15)); local s=""; for f in "$@"; do s="$s $(basename "$f")=$(stat -f%z "$f" 2>/dev/null || echo 0)B"; done; echo "[$label] 已运行 ${t}s$s"; done; }
if [ -s docs/dev/coach-visual-done.md ]; then echo "视觉报告已存在，跳过开发"; else
  echo "=== Claude 重做教练页视觉 ==="
  "$AGY" --model "$CLAUDE_MODEL" --print-timeout 30m -p "你在 AlgoFlow 项目根目录。读 docs/dev-coach-visual-task.md 并严格按它重做 AI 教练页视觉，直接改文件，最后写 docs/dev/coach-visual-done.md。只改 CoachPage.vue 模板/类名与 style.css 的 .coach-* 样式，不改功能逻辑与事件，不加依赖。完成后输出简短总结。" > docs/dev/coach-visual-claude.log 2>&1 &
  PID=$!; heartbeat "Claude视觉" "$PID" docs/dev/coach-visual-done.md; wait "$PID"
fi
echo "=== Gemini 视觉顾问 + Codex 越界审查（只读） ==="
PIDS=""
if [ -s docs/reviews/coach-visual-gemini.md ]; then echo "Gemini 已存在，跳过"; else "$AGY" --model "$GEMINI_MODEL" --print-timeout 20m -p "只读审查 AlgoFlow 教练页视觉重做：读 docs/dev-coach-visual-task.md、docs/dev/coach-visual-done.md、src/pages/CoachPage.vue、src/style.css 的 .coach-* 与现有页面样式。以视觉/交互顾问角度输出 Markdown：与现有风格是否统一、信息层级、移动端触控与留白、文案问题、改进建议清单。不要改文件。" > docs/reviews/coach-visual-gemini.md 2>docs/reviews/coach-visual-gemini.err & PIDS="$PIDS $!"; fi
if [ -s docs/reviews/coach-visual-codex.md ]; then echo "Codex 已存在，跳过"; else codex exec --sandbox read-only --skip-git-repo-check "只读审查 AlgoFlow 教练页视觉重做有无越界：读 docs/dev-coach-visual-task.md 与改动文件，核对功能逻辑/事件/coachApi/App.vue/其他页面未被改，npm test 结果。不要改文件，只输出 Markdown 结论与必须再修清单。" > docs/reviews/coach-visual-codex.md 2>docs/reviews/coach-visual-codex.err & PIDS="$PIDS $!"; fi
for p in $PIDS; do wait "$p"; done
echo "全部完成。报告 docs/dev/coach-visual-done.md，审查 docs/reviews/coach-visual-gemini.md 与 coach-visual-codex.md"
