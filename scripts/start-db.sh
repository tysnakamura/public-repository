#!/bin/bash
# PostgreSQL を固定ポート（DB_PORT）で起動する。競合するものがあれば先に停止する。
set -eu
root="$(cd "$(dirname "$0")/.." && pwd)"
. "$root/scripts/ports.env"
export PATH="/Applications/Docker.app/Contents/Resources/bin:$PATH"

cd "$root/task-board/backend"
# 自分の compose のDBが既に動いていれば、そのまま使う
if [ -n "$(docker compose ps --status running -q postgres 2>/dev/null)" ]; then
  echo "このアプリのDBは既にポート $DB_PORT で起動中です"; exit 0
fi
"$root/scripts/free-port.sh" "$DB_PORT"
docker compose up -d --wait
