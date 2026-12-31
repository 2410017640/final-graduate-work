#!/usr/bin/env bash
# 初始化数据库：创建 smart_rent 库并依次执行带数字前缀的建表脚本。
# 用法：DB_USER/DB_PASSWORD/DB_NAME 可用环境变量覆盖，默认 root/123456/smart_rent。
set -euo pipefail

DB_USER="${DB_USER:-root}"
DB_PASSWORD="${DB_PASSWORD:-123456}"
DB_NAME="${DB_NAME:-smart_rent}"

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
SQL_DIR="$SCRIPT_DIR/../smart-rent-server/sql"

export MYSQL_PWD="$DB_PASSWORD"

echo "==> 创建数据库 $DB_NAME（如不存在）"
mysql -u"$DB_USER" -e "CREATE DATABASE IF NOT EXISTS $DB_NAME DEFAULT CHARSET utf8mb4;"

for f in 01_init 02_house 03_tag 04_knowledge 05_question 06_appointment; do
  echo "==> 执行 $f.sql"
  mysql -u"$DB_USER" "$DB_NAME" < "$SQL_DIR/$f.sql"
done

unset MYSQL_PWD
echo "==> 数据库初始化完成"
