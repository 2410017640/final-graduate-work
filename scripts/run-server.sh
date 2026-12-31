#!/usr/bin/env bash
# 启动后端（需先运行 scripts/build.sh 生成 jar）。
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
ROOT="$SCRIPT_DIR/.."
PORT="${SERVER_PORT:-8081}"
JAR="$ROOT/smart-rent-server/target/smart-rent-server-1.0.0.jar"

if [[ ! -f "$JAR" ]]; then
  echo "未找到 $JAR，请先运行 scripts/build.sh"
  exit 1
fi

exec java -Dserver.port="$PORT" -jar "$JAR"
