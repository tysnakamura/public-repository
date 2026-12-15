#!/bin/bash
# バックエンド（画面も配信）を固定ポート（BACKEND_PORT）で起動する。フォアグラウンドで動く。
# 使い方: scripts/start-backend.sh [dev]   dev: テストデータ付きで起動
set -eu
root="$(cd "$(dirname "$0")/.." && pwd)"
. "$root/scripts/ports.env"
export JAVA_HOME="${JAVA_HOME:-$HOME/.jdks/temurin-25/Contents/Home}"

"$root/scripts/start-db.sh"
"$root/scripts/free-port.sh" "$BACKEND_PORT"

cd "$root/task-board/backend"
if [ "${1:-}" = "dev" ]; then
  exec ./gradlew bootRun --args='--spring.profiles.active=dev'
fi
exec ./gradlew bootRun
