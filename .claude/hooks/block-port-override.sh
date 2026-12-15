#!/bin/bash
# 固定ポートのルールを守らせる PreToolUse hook（CLAUDE.md「ポート固定ルール」参照）。
#  - server.port などでポートを変える起動を禁止
#  - bootRun / docker compose up の直接実行を禁止（scripts/start-*.sh 経由にする）
cmd=$(jq -r '.tool_input.command // ""')

if echo "$cmd" | grep -Eqi 'server\.port|SERVER_PORT|--port[ =]'; then
  echo "ポートの変更は禁止です。必ず既定ポート（8080 / 5432）で動かします。競合時は scripts/free-port.sh <port> で該当プロセスを停止してください（CLAUDE.md 参照）。" >&2
  exit 2
fi

# scripts/ 配下のスクリプトの実行そのものは許可（ポート変更の検査は上で済み）
if echo "$cmd" | grep -Eq '^[[:space:]]*(\./)?(/[^ ]*/)?scripts/(start-backend|start-db|free-port)\.sh'; then exit 0; fi

if echo "$cmd" | grep -Eq 'gradlew[^;&|]*bootRun|docker[[:space:]]+compose[^;&|]*[[:space:]]up'; then
  echo "サーバー/DBの起動は scripts/start-backend.sh（または scripts/start-db.sh）を使ってください。ポート競合を自動で解消し、既定ポートで起動します（CLAUDE.md 参照）。" >&2
  exit 2
fi
exit 0
