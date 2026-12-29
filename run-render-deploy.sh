#!/bin/bash
# AlgoFlow 全界面视觉重做：Codex 主做，Gemini 审查（Claude 额度紧张，本轮不派）
# 用法：cd ~/Desktop/AlgoFlow && bash run-ui-redesign.sh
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
CODEX_MODEL="${CODEX_MODEL:-gpt-6.3-astra}"
echo "Codex 主做模型：${CODEX_MODEL}"
echo "Gemini 审查模型：${GEMINI_MODEL}"

if [ -s docs/dev/render-deploy-done.md ]; then
  echo "docs/dev/render-deploy-done.md 已存在，跳过 Codex 重做（如需重跑，先删除该文件）"
else
  echo ""
  echo "=== Codex 全界面视觉重做中（只动 src/ 视觉与布局）... ==="
  codex exec --model "$CODEX_MODEL" --sandbox workspace-write --skip-git-repo-check "$(cat docs/dev-render-task.md)" \
    > docs/dev/render-deploy-codex.log 2>&1 &
  PID_X=$!
  START_TS=$(date +%s)
  while kill -0 "$PID_X" 2>/dev/null; do
    sleep 15
    kill -0 "$PID_X" 2>/dev/null || break
    ELAPSED=$(( $(date +%s) - START_TS ))
    LOGSIZE=$(wc -c < docs/dev/render-deploy-codex.log 2>/dev/null | tr -d ' ')
    echo "…已运行 ${ELAPSED}s｜日志 ${LOGSIZE}B"
  done
  if ! wait "$PID_X"; then
    echo "✗ Codex 运行失败，看 docs/dev/render-deploy-codex.log 最后几行"
    tail -n 30 docs/dev/render-deploy-codex.log
    exit 1
  fi
  echo "✓ Codex 重做完成，日志在 docs/dev/render-deploy-codex.log"
fi

REVIEW_PROMPT="你是代码审查员，只读审查，不要修改任何文件，不要运行命令。请阅读 docs/dev-render-task.md（本轮任务）、docs/dev/render-deploy-done.md 和 src/ 全部代码。逐条核对：1) 功能逻辑是否零改动（数据结构、localStorage 键、备份格式、路由 hash、coachApi 接口与超时、统计计算）；2) 是否越界改 backend/、public/manifest、图标、AlgoFlow-爬虫/；3) 是否新增依赖；4) 现有功能入口是否齐全无删减；5) 视觉是否达到任务要求（参考组合：Apple 健康骨架、多邻国进度激励、Keep 统计、Notion 配色；底部导航/层级、卡片分组、留白、字体层级、安全区、触控目标、状态齐全、教练页三块卡片与 mode 徽标）；6) 窄屏是否可能横向溢出。输出审查报告正文（Markdown）：每条给结论（通过/不通过/部分），最后给必须修复的问题清单。只输出报告正文，不要寒暄。"
echo ""
echo "=== Gemini 审查中... ==="
if [ -s docs/reviews/render-deploy-gemini.md ]; then
  echo "- render-deploy-gemini.md 已存在，跳过"
else
  "$AGY" --model "$GEMINI_MODEL" --print-timeout 20m --dangerously-skip-permissions -p "$REVIEW_PROMPT" > docs/reviews/render-deploy-gemini.md 2>docs/reviews/render-deploy-gemini.err &
  PID_G=$!
  START_TS=$(date +%s)
  while kill -0 "$PID_G" 2>/dev/null; do
    sleep 15
    kill -0 "$PID_G" 2>/dev/null || break
    ELAPSED=$(( $(date +%s) - START_TS ))
    echo "…审查已运行 ${ELAPSED}s"
  done
  wait "$PID_G" || true
  if [ -s docs/reviews/render-deploy-gemini.md ]; then echo "✓ docs/reviews/render-deploy-gemini.md 已生成"; else echo "✗ 审查报告为空，看 docs/reviews/render-deploy-gemini.err"; tail -n 20 docs/reviews/render-deploy-gemini.err; exit 1; fi
fi

echo ""
echo "全部完成：新界面、docs/dev/render-deploy-done.md、docs/reviews/render-deploy-gemini.md。"
echo "回到 Muse 那边说一句\"跑完了\"，它会验收，你刷新前端看效果。"
