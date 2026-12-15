---
name: fixed-ports
description: アプリ（task-board）のサーバーやDBを起動・再起動・動作確認するときに使う。ポート競合時は別ポートに逃げず、競合プロセスを停止して既定ポート（8080 / 5432）で起動する。
---

# 固定ポートで起動する

このアプリのポートは固定。別ポートで起動すると画面もAPIも動かない。

| 対象 | ポート | 定義 |
|---|---|---|
| バックエンド（画面も配信） | 8080 | `task-board/backend/src/main/resources/application.yaml`、`scripts/ports.env` |
| PostgreSQL | 5432 | `task-board/backend/compose.yaml`、`scripts/ports.env` |

## 手順
1. 起動は必ずスクリプトを使う。ポート競合は、中で自動的に解消される（競合プロセスを停止 → 既定ポートで起動）。
   - `scripts/start-backend.sh dev`：DB起動 → 8080 を空ける → テストデータ付きで起動（フォアグラウンド。Claude は `run_in_background` で実行する）
   - `scripts/start-db.sh`：DBだけ起動
   - `scripts/free-port.sh <port>`：指定ポートを空けるだけ
2. 起動確認：`curl -s http://127.0.0.1:8080/actuator/health`
3. 確認が終わったら、自分で起動したサーバーは PID を指定して停止する。

## 禁止
- `--server.port`、`SERVER_PORT`、`-Dserver.port` など、ポートを変える指定（hook でブロックされる）
- `./gradlew bootRun` や `docker compose up` の直接実行（hook でブロックされる）
- ポートが使用中だからといって、別ポートで一時的に起動すること
