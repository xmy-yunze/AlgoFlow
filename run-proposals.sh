#!/bin/bash
# 四模型协同第一轮：一键自动版
# Claude / Gemini 走反重力 CLI（agy --model），GPT 走 Codex，三家并行独立出方案，
# 最后由 Claude 对照汇总。用户只需运行这一条命令，不用来回传话。
# 用法：cd ~/Desktop/AlgoFlow && bash run-proposals.sh
set -u
cd "$(dirname "$0")" || exit 1
mkdir -p docs/proposals

# ---- 找 agy（反重力 CLI）----
AGY="$(command -v agy 2>/dev/null || true)"
if [ -z "$AGY" ] && [ -x "$HOME/.local/bin/agy" ]; then
  AGY="$HOME/.local/bin/agy"
fi
if [ -z "$AGY" ]; then
  echo "没找到 agy（反重力 CLI）。先在终端运行官方安装命令："
  echo "  curl -fsSL https://antigravity.google/cli/install.sh | bash"
  echo "装好后运行一次 agy 完成登录/初始化，再重新运行本脚本。"
  exit 1
fi
if ! command -v codex >/dev/null 2>&1; then
  echo "没找到 codex 命令，先确认 Codex CLI 已安装并登录。"
  exit 1
fi

# ---- 自动挑模型（可用环境变量 CLAUDE_MODEL / GEMINI_MODEL 覆盖）----
MODELS="$("$AGY" models 2>docs/proposals/agy-models.err)"
if [ -z "$MODELS" ]; then
  echo "agy models 没有输出，多半还没登录。先在终端运行一次 agy 完成登录，"
  echo "错误信息在 docs/proposals/agy-models.err"
  exit 1
fi
pick() { # $1=必须包含的关键词（小写），$2=要排除的关键词（可空）
  printf '%s\n' "$MODELS" | awk -v want="$1" -v ban="$2" '
    { line = tolower($0)
      if (index(line, want) && (ban == "" || !index(line, ban))) { print $1; exit } }'
}
CLAUDE_MODEL="${CLAUDE_MODEL:-$(pick claude '')}"
GEMINI_MODEL="${GEMINI_MODEL:-$(printf '%s\n' "$MODELS" | awk '{ l = tolower($0); if (index(l, "gemini") && index(l, "high") && !index(l, "orchestrator") && !index(l, "flash")) { print $1; exit } }')}"
[ -z "$GEMINI_MODEL" ] && GEMINI_MODEL="$(pick gemini orchestrator)"
if [ -z "$CLAUDE_MODEL" ] || [ -z "$GEMINI_MODEL" ]; then
  echo "没能从 agy models 里挑出 Claude / Gemini 模型，当前列表如下："
  printf '%s\n' "$MODELS"
  echo "可以手动指定后重试，例如：CLAUDE_MODEL=xxx GEMINI_MODEL=yyy bash run-proposals.sh"
  exit 1
fi
echo "Claude 模型：$CLAUDE_MODEL"
echo "Gemini 模型：$GEMINI_MODEL"
echo "GPT 模型：Codex（codex exec）"

PROMPT="$(cat docs/ai-coach-prompt.md)"
COMMON="\n\n补充要求：先读本项目 README.md 和 src/ 核实现状；不要阅读 docs/proposals/ 下其他模型的方案；只输出方案正文（Markdown），不要修改任何文件，不要运行命令，不要输出寒暄和过程说明。"
FULL_PROMPT="${PROMPT}${COMMON}"

# ---- 三家并行独立出方案（已有非空方案则跳过，不重复消耗额度）----
echo ""
echo "=== 三家并行出方案中（Claude / Gemini / GPT）... ==="
PID_CLAUDE=""; PID_GEMINI=""; PID_GPT=""
if [ -s docs/proposals/claude.md ]; then
  echo "- claude.md 已存在，跳过"
else
  "$AGY" --model "$CLAUDE_MODEL" --print-timeout 20m -p "$FULL_PROMPT" \
    > docs/proposals/claude.md 2>docs/proposals/claude.err &
  PID_CLAUDE=$!
fi
if [ -s docs/proposals/gemini.md ]; then
  echo "- gemini.md 已存在，跳过"
else
  "$AGY" --model "$GEMINI_MODEL" --print-timeout 20m -p "$FULL_PROMPT" \
    > docs/proposals/gemini.md 2>docs/proposals/gemini.err &
  PID_GEMINI=$!
fi
if [ -s docs/proposals/gpt.md ]; then
  echo "- gpt.md 已存在，跳过"
else
  codex exec "$FULL_PROMPT" \
    > docs/proposals/gpt.md 2>docs/proposals/gpt.err &
  PID_GPT=$!
fi

# 进度心跳：每 15 秒报一次已运行时间和各方案文件大小，免得干等
fsize() { wc -c < "docs/proposals/$1.md" 2>/dev/null | tr -d ' '; }
START_TS=$(date +%s)
while :; do
  RUNNING=""
  for pid in $PID_CLAUDE $PID_GEMINI $PID_GPT; do
    kill -0 "$pid" 2>/dev/null && RUNNING="yes"
  done
  [ -z "$RUNNING" ] && break
  sleep 15
  ELAPSED=$(( $(date +%s) - START_TS ))
  echo "…已运行 ${ELAPSED}s｜claude $(fsize claude)B｜gemini $(fsize gemini)B｜gpt $(fsize gpt)B（0B = 还在思考，没开始输出）"
done

FAIL=0
[ -n "$PID_CLAUDE" ] && { wait $PID_CLAUDE || FAIL=1; }
[ -n "$PID_GEMINI" ] && { wait $PID_GEMINI || FAIL=1; }
[ -n "$PID_GPT" ] && { wait $PID_GPT || FAIL=1; }
for f in claude gemini gpt; do
  if [ -s "docs/proposals/$f.md" ]; then
    echo "✓ docs/proposals/$f.md 已生成"
  else
    echo "✗ docs/proposals/$f.md 为空，看 docs/proposals/$f.err"
    FAIL=1
  fi
done
if [ "$FAIL" -ne 0 ]; then
  echo "有方案没生成，先处理上面的错误，再重新运行本脚本。"
  exit 1
fi

# ---- Claude 对照汇总 ----
echo ""
echo "=== Claude 对照汇总中... ==="
SUMMARY_PROMPT="你是总指挥。请阅读 docs/proposals/claude.md、docs/proposals/gpt.md、docs/proposals/gemini.md，并对照 README.md 和 src/ 核实项目现状。输出对照汇总正文（Markdown），包括：三家共识、主要分歧、与项目现状不符的说法、你的推荐方案及理由、第一版建议范围（只做 3 件事+明确不做）。只输出汇总正文，不要修改任何文件，不要写业务代码，不要输出寒暄和过程说明。"
"$AGY" --model "$CLAUDE_MODEL" --print-timeout 20m -p "$SUMMARY_PROMPT" \
  > docs/proposals/summary.md 2>docs/proposals/summary.err &
PID_SUMMARY=$!
START_TS=$(date +%s)
while kill -0 "$PID_SUMMARY" 2>/dev/null; do
  sleep 15
  kill -0 "$PID_SUMMARY" 2>/dev/null || break
  ELAPSED=$(( $(date +%s) - START_TS ))
  echo "…汇总已运行 ${ELAPSED}s｜summary $(fsize summary)B"
done
if wait $PID_SUMMARY && [ -s docs/proposals/summary.md ]; then
  echo "✓ docs/proposals/summary.md 已生成"
else
  echo "✗ 汇总失败，看 docs/proposals/summary.err"
  exit 1
fi

echo ""
echo "全部完成，方案都在 docs/proposals/ 下：claude.md / gemini.md / gpt.md / summary.md"
echo "回到 Muse 那边说一句\"跑完了\"，它会读文件核对并整理拍板选项。"
