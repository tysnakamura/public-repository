#!/bin/bash
# 指定ポートで LISTEN しているプロセスを停止して、ポートを空ける。
# 使い方: scripts/free-port.sh <port>
set -u
port="${1:?port を指定してください}"
export PATH="/Applications/Docker.app/Contents/Resources/bin:$PATH"

pids=$(lsof -nP -iTCP:"$port" -sTCP:LISTEN -t 2>/dev/null | sort -u)
[ -z "$pids" ] && { echo "ポート $port は空いています"; exit 0; }

# Docker が公開しているポートは、プロセスではなくコンテナを止める（Docker Desktop 自体は止めない）
cids=$(docker ps --filter "publish=$port" -q 2>/dev/null)
if [ -n "$cids" ]; then
  echo "ポート $port を公開しているコンテナを停止します: $(docker ps --filter "publish=$port" --format '{{.Names}}' | tr '\n' ' ')"
  docker stop $cids >/dev/null
fi

for pid in $(lsof -nP -iTCP:"$port" -sTCP:LISTEN -t 2>/dev/null | sort -u); do
  echo "ポート $port のプロセスを停止します: PID $pid ($(ps -o command= -p "$pid" | cut -c1-100))"
  kill "$pid" 2>/dev/null
done
for _ in 1 2 3 4 5; do
  lsof -nP -iTCP:"$port" -sTCP:LISTEN -t >/dev/null 2>&1 || { echo "ポート $port を空けました"; exit 0; }
  sleep 1
done
for pid in $(lsof -nP -iTCP:"$port" -sTCP:LISTEN -t 2>/dev/null | sort -u); do kill -9 "$pid" 2>/dev/null; done
sleep 1
lsof -nP -iTCP:"$port" -sTCP:LISTEN -t >/dev/null 2>&1 && { echo "ポート $port を空けられませんでした" >&2; exit 1; }
echo "ポート $port を空けました"
