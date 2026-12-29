#!/bin/bash
# AlgoFlow 接入 AMD Token Factory：Codex 写后端，Claude / Gemini 并行审查
# 用法：cd ~/Desktop/AlgoFlow && bash run-amd-integration.sh
# 注意：本脚本不需要 RADEON_API_KEY，写代码和测试都不真调 AMD；Key 只在联调时放环境变量
set -u
cd "$(dirname "$0")" || exit 1
mkdir -p docs/dev docs/reviews

AGY="$(command -v agy 2>/dev/null || true)"
[ -z "$AGY" ] && [ -x "$HOME/.local/bin/agy" ] && AGY="$HOME/.local/bin/agy"
if [ -z "$AGY" ]; then echo "没找到 agy，先确认反重力 CLI 已安装登录。"; exit 1; fi
if ! command -v codex >/dev/null 2>&1; then echo "没找到 codex，先确认 Codex CLI 已安装登录。"; exit 1; fi

MODELS="$("$AGY" models 2>docs/dev/agy-models.err)"
if [ -z "$MODELS" ]; then echo "agy models 无输出，多半没登录，先运行一次 agy。"; exit 1; fi
GEMINI_MODEL="${GEMINI_MODEL:-$(printf '%s\n' "$MODELS" | awk '{ l=tolower($0); if (index(l,"gemini") && index(l,"high") && !index(l,"orchestrator") && !index(l,"flash")) { print $1; exit } }')}"
[ -z "$GEMINI_MODEL" ] && GEMINI_MODEL="$(printf '%s\n' "$MODELS" | awk '{ l=tolower($0); if (index(l,"gemini") && !index(l,"orchestrator")) { print $1; exit } }')"
CLAUDE_MODEL="${CLAUDE_MODEL:-$(printf '%s\n' "$MODELS" | awk '{ l=tolower($0); if (index(l,"claude")) { print $1; exit } }')}"
echo "Claude 审查模型：$CLAUDE_MODEL"
echo "Gemini 审查模型：$GEMINI_MODEL"
CODEX_MODEL="${CODEX_MODEL:-gpt-6.3-astra}"
echo "GPT 模型：Codex 指定 ${CODEX_MODEL}（见 docs/dev/amd-integration-codex.log 头部 model 行核对）"

if [ -s docs/dev/amd-integration-done.md ]; then
  echo "docs/dev/amd-integration-done.md 已存在，跳过 Codex 开发（如需重跑，先删除该文件）"
else
  echo ""
  echo "=== Codex 接入 AMD 真模型中（只动 backend/ 和开发报告）... ==="
  codex exec --model "$CODEX_MODEL" --sandbox workspace-write --skip-git-repo-check "$(cat docs/dev-amd-task.md)" \
    > docs/dev/amd-integration-codex.log 2>&1 &
  PID_CODEX=$!
  START_TS=$(date +%s)
  while kill -0 "$PID_CODEX" 2>/dev/null; do
    sleep 15
    kill -0 "$PID_CODEX" 2>/dev/null || break
    ELAPSED=$(( $(date +%s) - START_TS ))
    LOGSIZE=$(wc -c < docs/dev/amd-integration-codex.log 2>/dev/null | tr -d ' ')
    echo "…已运行 ${ELAPSED}s｜日志 ${LOGSIZE}B"
  done
  if ! wait "$PID_CODEX"; then
    echo "✗ Codex 运行失败，看 docs/dev/amd-integration-codex.log 最后几行"
    tail -n 30 docs/dev/amd-integration-codex.log
    exit 1
  fi
  echo "✓ Codex 开发完成，日志在 docs/dev/amd-integration-codex.log"
fi

REVIEW_PROMPT="你是代码审查员，只读审查，不要修改任何文件，不要运行命令。请阅读 docs/dev-amd-task.md（本轮任务）、docs/ai-coach-decision.md（规格）、docs/dev/amd-integration-done.md 和 backend/ 全部代码。逐条核对：1) Key 是否只走环境变量、有无硬编码或日志泄露；2) 无 Key/超时/429/非法 JSON 是否都降级 RULE_FALLBACK 且不抛异常给前端；3) 推荐题与计划题是否校验真实题库 problemId；4) 接口路径与出参结构是否未改；5) 是否越界改 src/、public/、manifest；6) 新增依赖坐标与版本是否合理、是否切了镜像源；7) 测试是否覆盖降级与校验、是否真调外部接口。输出审查报告正文（Markdown）：每条给结论（通过/不通过/部分），最后给必须修复的问题清单。只输出报告正文，不要寒暄。"
echo ""
echo "=== Claude / Gemini 并行审查中... ==="
PID_C=""; PID_G=""
if [ -s docs/reviews/amd-integration-claude.md ]; then echo "- amd-integration-claude.md 已存在，跳过"; else
  "$AGY" --model "$CLAUDE_MODEL" --print-timeout 20m -p "$REVIEW_PROMPT" > docs/reviews/amd-integration-claude.md 2>docs/reviews/amd-integration-claude.err & PID_C=$!
fi
if [ -s docs/reviews/amd-integration-gemini.md ]; then echo "- amd-integration-gemini.md 已存在，跳过"; else
  "$AGY" --model "$GEMINI_MODEL" --dangerously-skip-permissions --print-timeout 20m -p "$REVIEW_PROMPT" > docs/reviews/amd-integration-gemini.md 2>docs/reviews/amd-integration-gemini.err & PID_G=$!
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
for f in amd-integration-claude amd-integration-gemini; do
  if [ -s "docs/reviews/$f.md" ]; then echo "✓ docs/reviews/$f.md 已生成"; else echo "✗ docs/reviews/$f.md 为空，看 docs/reviews/$f.err"; FAIL=1; fi
done
[ "$FAIL" -ne 0 ] && { echo "审查有失败，先看上面的错误。"; exit 1; }

echo ""
echo "全部完成：接入代码、docs/dev/amd-integration-done.md、docs/reviews/ 两份审查。"
echo "回到 Muse 那边说一句\"跑完了\"，它会验收，再陪你放 Key 联调。"
