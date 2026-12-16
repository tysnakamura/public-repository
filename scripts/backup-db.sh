#!/bin/bash
# DB を pg_dump で SQL ファイルに保存する。使い方: scripts/backup-db.sh [保存先フォルダ]（省略時は backups/）
# 復元の手順は README の「バックアップと復元」を参照。
set -eu
root="$(cd "$(dirname "$0")/.." && pwd)"
dir="${1:-$root/backups}"
mkdir -p "$dir"
dir="$(cd "$dir" && pwd)"
export PATH="/Applications/Docker.app/Contents/Resources/bin:$PATH"

"$root/scripts/start-db.sh" >/dev/null

out="$dir/taskboard-$(date +%Y%m%d-%H%M%S).sql"
umask 077   # 中身は個人のタスクなので、自分だけが読めるようにする
cd "$root/task-board/backend"
if ! docker compose exec -T postgres pg_dump -U taskboard --clean --if-exists taskboard > "$out"; then
  echo "バックアップに失敗しました。不完全なファイルが残っています: $out" >&2
  exit 1
fi
echo "バックアップしました: $out"
