#!/usr/bin/env bash
# 启动前端开发服务器（默认 http://localhost:5173）。
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
ROOT="$SCRIPT_DIR/.."

cd "$ROOT/smart-rent-frontend"
npm install
exec npm run dev
