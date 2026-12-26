#!/bin/bash
# 四模型协同第二轮：Codex 写后端（mock 版），Claude / Gemini 只读审查
# 用法：cd ~/Desktop/AlgoFlow && bash run-dev-backend.sh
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
  echo "GPT 模型：Codex 默认模型（见 docs/dev/backend-codex.log 头部 model 行）"
} | tee docs/dev/models.txt

# ---- 第一步：Codex 写后端 ----
if [ -s docs/dev-report-backend.md ] && [ -d backend ]; then
  echo "backend/ 和开发报告已存在，跳过 Codex 写后端（如需重跑，先改名或删除 docs/dev-report-backend.md）"
else
  echo ""
  echo "=== Codex 写后端中（mock 版，只动 backend/）... ==="
  codex exec --sandbox workspace-write --skip-git-repo-check "$(cat docs/dev-backend-task.md)" \
    > docs/dev/backend-codex.log 2>&1 &
  PID_CODEX=$!
  START_TS=$(date +%s)
  while kill -0 "$PID_CODEX" 2>/dev/null; do
    sleep 15
    kill -0 "$PID_CODEX" 2>/dev/null || break
    ELAPSED=$(( $(date +%s) - START_TS ))
    NFILES=$(find backend -type f 2>/dev/null | wc -l | tr -d ' ')
    LOGSIZE=$(wc -c < docs/dev/backend-codex.log 2>/dev/null | tr -d ' ')
    echo "…已运行 ${ELAPSED}s｜backend/ 已有 ${NFILES} 个文件｜日志 ${LOGSIZE}B"
  done
  if ! wait "$PID_CODEX"; then
    echo "✗ Codex 运行失败，看 docs/dev/backend-codex.log 最后几行"
    tail -n 30 docs/dev/backend-codex.log
    exit 1
  fi
  echo "✓ Codex 写后端完成，日志在 docs/dev/backend-codex.log"
fi

# ---- 第二步：Claude / Gemini 只读审查（并行）----
REVIEW_PROMPT="你是代码审查员，只读审查，不要修改任何文件，不要运行命令。请阅读 docs/ai-coach-decision.md（规格）、docs/dev-backend-task.md（任务）、docs/dev-report-backend.md（开发报告）和 backend/ 全部代码。输出审查报告正文（Markdown）：1) 是否符合规格接口与规则口径（完成状态看数组最后一条、待复习判定、Session 字段完整、推荐题真实 id、NEW 不在已完成集合）；2) 有没有越界改动 src/ 等禁止区域的迹象；3) mock 是否真的无密钥可启动；4) 测试覆盖与明显 bug；5) 必须修的问题清单（按严重程度）与建议。只输出报告正文，不要寒暄。"
echo ""
echo "=== Claude / Gemini 并行审查后端中... ==="
PID_C=""; PID_G=""
if [ -s docs/reviews/backend-claude.md ]; then echo "- backend-claude.md 已存在，跳过"; else
  "$AGY" --model "$CLAUDE_MODEL" --print-timeout 20m -p "$REVIEW_PROMPT" > docs/reviews/backend-claude.md 2>docs/reviews/backend-claude.err & PID_C=$!
fi
if [ -s docs/reviews/backend-gemini.md ]; then echo "- backend-gemini.md 已存在，跳过"; else
  "$AGY" --model "$GEMINI_MODEL" --print-timeout 20m -p "$REVIEW_PROMPT" > docs/reviews/backend-gemini.md 2>docs/reviews/backend-gemini.err & PID_G=$!
fi
START_TS=$(date +%s)
while :; do
  RUNNING=""
  for pid in $PID_C $PID_G; do kill -0 "$pid" 2>/dev/null && RUNNING="yes"; done
  [ -z "$RUNNING" ] && break
  sleep 15
  ELAPSED=$(( $(date +%s) - START_TS ))
  echo "…审查已运行 ${ELAPSED}s"
done
FAIL=0
[ -n "$PID_C" ] && { wait $PID_C || FAIL=1; }
[ -n "$PID_G" ] && { wait $PID_G || FAIL=1; }
for f in backend-claude backend-gemini; do
  if [ -s "docs/reviews/$f.md" ]; then echo "✓ docs/reviews/$f.md 已生成"; else echo "✗ docs/reviews/$f.md 为空，看 docs/reviews/$f.err"; FAIL=1; fi
done
[ "$FAIL" -ne 0 ] && { echo "审查有失败，先看上面的错误。"; exit 1; }

echo ""
echo "全部完成：backend/ 代码、docs/dev-report-backend.md 开发报告、docs/reviews/ 两份审查。"
echo "回到 Muse 那边说一句\"跑完了\"，它会读文件验收并安排前端联调。"
