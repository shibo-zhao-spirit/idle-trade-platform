#!/usr/bin/env bash
# 停止旧物新主交易平台 + 智能客服 Agent（保留数据卷）
# 用法: ./stop-all.sh [客服仓库路径]   默认 ../idle-trade-support-agent（与本仓库并排）
set -e
cd "$(dirname "$0")"
SUPPORT_DIR="${1:-../idle-trade-support-agent}"

if [ -d "$SUPPORT_DIR" ]; then
  echo "==> 停止智能客服 Agent..."
  (cd "$SUPPORT_DIR" && docker compose down)
fi
echo "==> 停止交易平台..."
COMPOSE_PROJECT_NAME=campus-idle-trade docker compose down
echo "已停止（数据卷保留）。"
