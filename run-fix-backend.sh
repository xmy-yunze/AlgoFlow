#!/bin/bash
# 四模型协同修复轮：Codex 按审查清单修后端，Claude / Gemini 复审
# 用法：cd ~/Desktop/AlgoFlow && bash run-fix-backend.sh
set -u
cd "$(dirname "$0")" || exit 1
mkdir -p docs/dev docs/reviews

AGY="$(command -v agy 2>/dev/null || true)"
[ -z "$AGY" ] && [ -x "$HOME/.local/bin/agy" ] && AGY="$HOME/.local/bin/agy"
if [ -z "$AGY" ]; then echo "没找到 agy，先确认反重力 CLI 已安装登录。"; exit 1; fi
if ! command -v codex >/dev/null 2>&1; then echo "没找到 codex，先确认 Codex CLI 已安装登录。"; exit 1; fi

MODELS="$("$AGY" models 2>docs/dev/agy-models.err)"
if [ -z "$MODELS" ]; then echo "agy models 无输出，多半没登录，先运行一次 agy。"; exit 1; fi
pick() { printf '%s\n' "$MODELS" | awk -v want="$1" -v ban="$2" '{ l=tolower($0); if (index(l,want) && (ban=="" || !index(l,ban))) { print $1; exit } }'; }
CLAUDE_MODEL="${CLAUDE_MODEL:-$(pick claude '')}"
GEMINI_MODEL="${GEMINI_MODEL:-$(printf '%s\n' "$MODELS" | awk '{ l=tolower($0); if (index(l,"gemini") && index(l,"high") && !index(l,"orchestrator") && !index(l,"flash")) { print $1; exit } }')}"
[ -z "$GEMINI_MODEL" ] && GEMINI_MODEL="$(pick gemini orchestrator)"
{
  echo "Claude 模型：$CLAUDE_MODEL"
  echo "Gemini 模型：$GEMINI_MODEL"
  echo "GPT 模型：Codex 默认模型（见 docs/dev/backend-fix-codex.log 头部 model 行）"
} | tee docs/dev/models-fix.txt

# ---- 第一步：Codex 修复 ----
if [ -s docs/dev/backend-fix-done.md ]; then
  echo "docs/dev/backend-fix-done.md 已存在，跳过 Codex 修复（如需重跑，先删除该文件）"
else
  echo ""
  echo "=== Codex 修复后端中（只动 backend/ 和开发报告）... ==="
  codex exec --sandbox workspace-write --skip-git-repo-check "$(cat docs/dev-backend-fix-task.md)

修复完成后另外写一份 docs/dev/backend-fix-done.md，逐条对应修复清单 1-9 说明改了什么、补了什么测试、测试是否实际跑过。" \
    > docs/dev/backend-fix-codex.log 2>&1 &
  PID_CODEX=$!
  START_TS=$(date +%s)
  while kill -0 "$PID_CODEX" 2>/dev/null; do
    sleep 15
    kill -0 "$PID_CODEX" 2>/dev/null || break
    ELAPSED=$(( $(date +%s) - START_TS ))
    LOGSIZE=$(wc -c < docs/dev/backend-fix-codex.log 2>/dev/null | tr -d ' ')
    echo "…已运行 ${ELAPSED}s｜日志 ${LOGSIZE}B"
  done
  if ! wait "$PID_CODEX"; then
    echo "✗ Codex 运行失败，看 docs/dev/backend-fix-codex.log 最后几行"
    tail -n 30 docs/dev/backend-fix-codex.log
    exit 1
  fi
  echo "✓ Codex 修复完成，日志在 docs/dev/backend-fix-codex.log"
fi

# ---- 第二步：Claude / Gemini 复审（并行）----
REVIEW_PROMPT="你是代码审查员，只读复审，不要修改任何文件，不要运行命令。这是修复轮复审：请阅读 docs/dev-backend-fix-task.md（修复清单 1-9）、docs/ai-coach-decision.md（规格）、docs/dev-report-backend.md、docs/dev/backend-fix-done.md 和 backend/ 全部代码。逐条核对修复清单 1-9 是否真的修好（看代码和测试，不要只信报告），指出没修好或修出新问题的地方；再看有没有越界改动 src/ 等禁止区域、有没有改接口路径与出参结构。输出复审报告正文（Markdown）：每条清单给结论（已修/未修/部分），最后给必须再修的问题清单。只输出报告正文，不要寒暄。"
echo ""
echo "=== Claude / Gemini 并行复审中... ==="
PID_C=""; PID_G=""
if [ -s docs/reviews/backend-fix-claude.md ]; then echo "- backend-fix-claude.md 已存在，跳过"; else
  "$AGY" --model "$CLAUDE_MODEL" --print-timeout 20m -p "$REVIEW_PROMPT" > docs/reviews/backend-fix-claude.md 2>docs/reviews/backend-fix-claude.err & PID_C=$!
fi
if [ -s docs/reviews/backend-fix-gemini.md ]; then echo "- backend-fix-gemini.md 已存在，跳过"; else
  "$AGY" --model "$GEMINI_MODEL" --print-timeout 20m -p "$REVIEW_PROMPT" > docs/reviews/backend-fix-gemini.md 2>docs/reviews/backend-fix-gemini.err & PID_G=$!
fi
START_TS=$(date +%s)
while :; do
  RUNNING=""
  for pid in $PID_C $PID_G; do kill -0 "$pid" 2>/dev/null && RUNNING="yes"; done
  [ -z "$RUNNING" ] && break
  sleep 15
  ELAPSED=$(( $(date +%s) - START_TS ))
  echo "…复审已运行 ${ELAPSED}s"
done
FAIL=0
[ -n "$PID_C" ] && { wait $PID_C || FAIL=1; }
[ -n "$PID_G" ] && { wait $PID_G || FAIL=1; }
for f in backend-fix-claude backend-fix-gemini; do
  if [ -s "docs/reviews/$f.md" ]; then echo "✓ docs/reviews/$f.md 已生成"; else echo "✗ docs/reviews/$f.md 为空，看 docs/reviews/$f.err"; FAIL=1; fi
done
[ "$FAIL" -ne 0 ] && { echo "复审有失败，先看上面的错误。"; exit 1; }

echo ""
echo "全部完成：修复代码、docs/dev/backend-fix-done.md、docs/reviews/ 两份复审。"
echo "回到 Muse 那边说一句\"跑完了\"，它会验收并安排本机测试与前端联调。"
