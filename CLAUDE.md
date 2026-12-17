# Git / GitHub 運用ルール（必ず守ること）

リポジトリ: `tysnakamura/public-repository`（デフォルトブランチ: `main`）。
`gh` は `~/bin/gh` にある。PATH に無い場合は `export PATH="$HOME/bin:$PATH"` を先に実行する。

## 1. Issue 先行
- 作業（コード・ドキュメント変更）を始める前に、必ず対応する Issue を用意する。既存 Issue があればそれを使い、無ければ `gh issue create` で作成する。
- Issue には「背景・目的」「対応内容」「受け入れ条件」を書く。`.github/ISSUE_TEMPLATE/` の項目に合わせる。
- Issue が無い状態でブランチ・コミットを作らない。ユーザーの依頼が曖昧で Issue 化できない場合は、先にユーザーへ確認する。

## 2. ブランチ
- 必ず最新の `main` から切る（`git switch main && git pull` の後に `git switch -c ...`）。
- 命名: `<type>/<issue番号>-<英語kebab-case slug>`
  - type は `feat` / `fix` / `docs` / `chore` / `refactor` / `test` のいずれか
  - 例: `feat/12-card-order`、`fix/20-db-healthcheck`
- 1 Issue = 1 ブランチ = 1 PR を基本とする。

## 3. main への操作禁止
- `main` 上で commit しない。`main` へ直接 push しない。
- force push、リモートブランチの削除、履歴の書き換え（reset / rebase 等）はしない。
- 現在のブランチが `main` のまま変更・コミットしそうになったら、手を止めてブランチを作る。

## 4. コミット
- メッセージは日本語、1 行目に変更内容の要約（既存履歴の書式に合わせる）。
- 末尾に関連 Issue を `Refs #<番号>` で記載する。
- 無関係な変更を 1 コミットに混ぜない。

## 5. Pull Request
- `gh pr create` で作成する。タイトルは日本語、本文は `.github/pull_request_template.md` に沿って記入し、`Closes #<番号>` を必ず含める。
- push と PR 作成の前に、ブランチ名・Issue 番号・差分を確認する。
- マージはユーザーが明示的に指示した場合のみ行う。承認なしに `gh pr merge` を実行しない。

## 6. 迷ったら
- 上記のどれかに当てはまらない・例外が必要だと感じたら、実行前にユーザーへ確認する。ルールを黙って破らない。

# 品質チェック

- 実装や修正が終わったら、PR を作る前に、スキル `quality-check`（`.claude/skills/quality-check/`）の手順でチェックする（`./gradlew check` とレビュー観点）。

# サーバー起動・ポート固定ルール（必ず守ること）

- このアプリのポートは固定: **バックエンド（画面も配信）は 8080、PostgreSQL は 5432**（`scripts/ports.env`）。別ポートで起動すると画面もAPIも動かないため、**一時的にでも別ポートで起動しない**（`--server.port`、`SERVER_PORT` 等は禁止）。
- ポートが競合したら、**必ずそのポートを使っているプロセスを停止して**、既定ポートで起動する。
- 起動は必ずスクリプトを使う（競合の解消まで自動で行う）。`./gradlew bootRun` や `docker compose up` を直接実行しない。
  - `scripts/start-backend.sh dev`：DB起動 → 8080 を空ける → テストデータ付きで起動（フォアグラウンド。Claude は `run_in_background` で実行）
  - `scripts/start-db.sh`：DBのみ起動 / `scripts/free-port.sh <port>`：指定ポートを空ける
- 強制する仕組み: `.claude/hooks/block-port-override.sh`（PreToolUse hook。ポート変更・直接起動をブロック）と、スキル `fixed-ports`（`.claude/skills/fixed-ports/`。skill-creator で作成。サーバーの起動・動作確認のときは、このスキルの手順に従う。評価ケースは `evals/`）。
- 動作確認で自分が起動したサーバーは、確認後に PID を指定して停止する。

# フォルダ構成

- `task-board/backend/`：Spring Boot（Java・Gradle・`compose.yaml`・テスト）。Gradle コマンドはここで実行する。
- `task-board/frontend/`：画面（HTML / CSS / JS、フレームワークなし）。Gradle が `static/` にコピーして配信するので、変更したらサーバーを再起動する。
- `task-board/docs/`：設計書、`task-board/prototype/`：画面プロトタイプ（設計用）、`scripts/`：起動スクリプト。
