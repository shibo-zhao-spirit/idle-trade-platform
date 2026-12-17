#!/usr/bin/env bash
# 一键启动旧物新主交易平台 + 智能客服 Agent
# 用法: ./start-all.sh [客服仓库路径]   默认 ../idle-trade-support-agent（与本仓库并排）
set -e
cd "$(dirname "$0")"
SUPPORT_DIR="${1:-../idle-trade-support-agent}"

echo "==> 启动交易平台..."
COMPOSE_PROJECT_NAME=campus-idle-trade docker compose up -d --build

if [ -d "$SUPPORT_DIR" ]; then
  echo "==> 启动智能客服 Agent ($SUPPORT_DIR)..."
  (cd "$SUPPORT_DIR" && docker compose up -d --build)
else
  echo "!! 未找到客服仓库: $SUPPORT_DIR，跳过客服（可传路径参数覆盖）"
fi

wait_port() {
  local name="$1" url="$2"
  for i in $(seq 1 60); do
    if curl -sf -o /dev/null "$url"; then echo "OK  $name -> $url"; return 0; fi
    sleep 2
  done
  echo "!! $name 120 秒内未就绪: $url（docker compose ps / logs 查看）"
  return 1
}

echo "==> 等待服务就绪..."
wait_port "交易前端" "http://localhost:${FRONTEND_PORT:-5173}/" || true
if [ -d "$SUPPORT_DIR" ]; then
  wait_port "客服后端" "http://localhost:8090/api/health" || true
fi

IP=$(hostname -I 2>/dev/null | awk '{print $1}')
echo ""
echo "交易平台: http://${IP:-localhost}:${FRONTEND_PORT:-5173}"
echo "客服独立页: http://${IP:-localhost}:5175 （交易页右下角也可直接用）"
