#!/bin/bash
set -u
cd "$(dirname "$0")" || exit 1
mkdir -p docs/dev docs/reviews
AGY="$(command -v agy || echo "$HOME/.local/bin/agy")"
MODELS="$("$AGY" models 2>/dev/null)"
CLAUDE_MODEL="${CLAUDE_MODEL:-$(echo "$MODELS" | grep -i claude | head -1 | awk '{print $1}')}"
GEMINI_MODEL="${GEMINI_MODEL:-$(echo "$MODELS" | grep -i gemini | grep -iv flash | grep -iv orchestrator | head -1 | awk '{print $1}')}"
heartbeat(){ local label="$1" pid="$2"; shift 2; local t=0; while kill -0 "$pid" 2>/dev/null; do sleep 15; t=$((t+15)); local s=""; for f in "$@"; do s="$s $(basename "$f")=$(stat -f%z "$f" 2>/dev/null || echo 0)B"; done; echo "[$label] 已运行 ${t}s$s"; done; }
if [ -s docs/dev/pwa-visual-done.md ]; then echo "报告已存在，跳过开发"; else
  echo "=== Claude 做 PWA + 教练页视觉 ==="
  "$AGY" --model "$CLAUDE_MODEL" --print-timeout 30m -p "你在 AlgoFlow 项目根目录。读 docs/dev-pwa-visual-task.md 并严格按它完成 PWA 与教练页视觉，直接改文件，最后写 docs/dev/pwa-visual-done.md。不改功能逻辑/localStorage/备份格式，不加依赖，Service Worker 绝不缓存 /api/ 与训练数据。完成后输出简短总结。" > docs/dev/pwa-visual-claude.log 2>&1 &
  PID=$!; heartbeat "Claude开发" "$PID" docs/dev/pwa-visual-done.md; wait "$PID"
fi
echo "=== Gemini 视觉顾问 + Codex 审查（只读） ==="
PIDS=""
if [ -s docs/reviews/pwa-visual-gemini.md ]; then echo "Gemini 已存在，跳过"; else "$AGY" --model "$GEMINI_MODEL" --print-timeout 20m -p "只读审查 AlgoFlow PWA+教练页视觉：读 docs/dev-pwa-visual-task.md、docs/dev/pwa-visual-done.md 与改动文件。以视觉/交互顾问角度输出 Markdown：风格统一、信息层级、移动端体验、PWA 安装体验问题与改进清单。不要改文件。" > docs/reviews/pwa-visual-gemini.md 2>docs/reviews/pwa-visual-gemini.err & PIDS="$PIDS $!"; fi
if [ -s docs/reviews/pwa-visual-codex.md ]; then echo "Codex 已存在，跳过"; else codex exec --sandbox read-only --skip-git-repo-check "只读审查 AlgoFlow PWA+教练页视觉有无越界与风险：manifest/icons/sw 注册与缓存策略（不得缓存 /api/ 与训练数据、不卡旧版）、安全区、功能逻辑未改、npm test/build 证据。不要改文件，只输出 Markdown 结论与必须再修清单。" > docs/reviews/pwa-visual-codex.md 2>docs/reviews/pwa-visual-codex.err & PIDS="$PIDS $!"; fi
for p in $PIDS; do wait "$p"; done
echo "全部完成。报告 docs/dev/pwa-visual-done.md，审查 docs/reviews/pwa-visual-gemini.md 与 pwa-visual-codex.md"
