#!/usr/bin/env bash
# 构建后端（mvn package）与前端（npm build）。
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
ROOT="$SCRIPT_DIR/.."

echo "==> 构建后端"
(cd "$ROOT/smart-rent-server" && mvn -q -DskipTests clean package)

echo "==> 构建前端"
(cd "$ROOT/smart-rent-frontend" && npm install && npm run build)

echo "==> 构建完成"
