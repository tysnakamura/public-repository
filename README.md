# タスクボード（task-board）

Trello のような **カンバン形式のタスク管理Webアプリ**。「ボード → 列 → カード」の構造で、カードをドラッグ&ドロップして進捗を管理する。

スクール課題として、**要件定義 → 設計 → 実装 → テスト** の一連の開発工程を経験することが目的（学習用。利用者は開発者本人1人、自分のPC上で動かす）。

## 主な機能

| 分類 | 内容 |
|---|---|
| カード | 追加・編集（タイトル・説明・優先度・期限）・削除（確認あり） |
| 移動 | ドラッグ&ドロップで、列間の移動・同じ列内の並び替え |
| 表示 | 優先度（高・中・低）の色とラベル、期限表示と期限切れの強調、列ごとのカード件数 |
| 並び順 | 列ごとに手動 / 優先度順 / 期限順を切替（表示のみ変更） |
| 検索 | タイトル・説明文のキーワードで絞り込み、結果をボード画面に表示 |
| ボード | 作成・切替・名前変更・削除（最後の1つは削除不可）。初回は既定ボード（To Do / Doing / Done）を自動作成 |
| 列 | 追加（ボードごとに最大8列）・名前変更・完了列の指定・削除・見出しのドラッグで並び替え |
| 保存 | 操作のたびに PostgreSQL へ保存。再起動しても残る |

機能の一覧と受け入れ基準は、[機能要件](task-board/docs/02-functional-requirements.md)・[要件定義書](task-board/docs/01-requirements.md) を参照。

## 技術スタック

| 領域 | 技術 |
|---|---|
| バックエンド | Java 25（Temurin） / Spring Boot 4.2.0（Spring Web MVC） / Gradle 9.9.4 |
| DBアクセス | Spring JDBC（`JdbcClient`）/ Flyway 12.11.0（マイグレーション） |
| データベース | PostgreSQL 17（Docker Compose で起動） |
| フロントエンド | HTML / CSS / JavaScript（フレームワーク・外部ライブラリなし） |
| テスト | JUnit 6 / Spring Boot Test / Testcontainers 2.0.5（本物の PostgreSQL で検証） |

画面（`frontend/`）は Gradle のビルド時に `static/` へコピーされ、**バックエンドが画面と API の両方を配信する**。選定理由と全ライブラリのバージョンは [技術スタック](task-board/docs/05-tech-stack.md) を参照。

```
ブラウザ ── HTTP（JSON） ──> Spring Boot（127.0.0.1:8080）── SQL（JDBC）──> PostgreSQL 17（127.0.0.1:5432, Docker）
```

サーバー内は Controller → Service → Repository の3層。DB のテーブルは `boards` → `columns` → `cards` の親子関係（外部キー・削除の連鎖あり）。

## 必要な環境

- macOS（開発PC）と Chrome 最新版（画面幅 1024px 以上）
- JDK 25（Eclipse Temurin）。`~/.jdks/temurin-25` に置くと、起動スクリプトが自動で使う。別の場所なら `JAVA_HOME` で指定する
- Docker Desktop（PostgreSQL の起動に使う）
  - `docker` が見つからない場合は、PATH に `/Applications/Docker.app/Contents/Resources/bin` を加える

Gradle は Wrapper（`gradlew`）が自動で取得するので、別途の導入は不要。

## 起動方法

リポジトリ直下で、スクリプトを実行する。

```bash
scripts/start-backend.sh        # DB起動 → 8080 を空ける → サーバー起動（テーブルは Flyway が自動作成）
scripts/start-backend.sh dev    # 上記 + テストデータを投入して起動（動作確認向け）
```

起動したら、ブラウザで <http://127.0.0.1:8080> を開く。停止は、ターミナルで `Ctrl+C`。

| スクリプト | 内容 |
|---|---|
| `scripts/start-backend.sh [dev]` | DB 起動 → ポート解放 → バックエンド起動（フォアグラウンド） |
| `scripts/start-db.sh` | PostgreSQL のみ起動 |
| `scripts/free-port.sh <port>` | 指定ポートを使っているプロセスを停止 |
| `scripts/backup-db.sh [フォルダ]` | DB を SQL ファイルにバックアップ（[手順](#バックアップと復元)） |

### ポートは固定

バックエンドは **8080**、PostgreSQL は **5432**（`scripts/ports.env`）。別ポートでは画面も API も動かない。ポートが競合したら、別ポートに逃げず、使用中のプロセスを停止して既定ポートで起動する（スクリプトが自動で行う）。`./gradlew bootRun` や `docker compose up` は直接実行しない。

### 動作確認

```bash
curl http://127.0.0.1:8080/actuator/health   # "db":{"status":"UP"} なら DB に接続できている
curl http://127.0.0.1:8080/api/boards        # ボード一覧
```

DB の中身を見る：

```bash
cd task-board/backend
docker compose exec postgres psql -U taskboard -d taskboard -c '\dt'
```

データを初期化したいときは、`docker compose down -v` で DB のボリュームごと破棄してから、再度起動する。

## バックアップと復元

削除は元に戻せず、データは Docker のボリュームにしかないので、大事なタスクを入れるならときどきバックアップを取る（自動化はしていない）。

```bash
scripts/backup-db.sh                  # backups/taskboard-日時.sql に保存（Git の管理対象外）
scripts/backup-db.sh ~/Documents/tb   # 保存先を指定する場合
```

復元すると、**現在のデータはバックアップの内容に置き換わる**（バックアップ後の変更は失われる）。必要なら先に現在のデータもバックアップする。

1. サーバーを停止する（起動したターミナルで `Ctrl+C`）
2. `scripts/start-db.sh` で DB だけを起動する
3. 次を実行する（ファイル名は復元したいものに置き換える。途中で失敗した場合は、何も変更されない）

```bash
cd task-board/backend
docker compose exec -T postgres psql -U taskboard -d taskboard -v ON_ERROR_STOP=1 --single-transaction < ../../backups/taskboard-YYYYMMDD-HHMMSS.sql
```

4. サーバーを起動し直して、画面で内容を確認する

## テスト

```bash
cd task-board/backend
export JAVA_HOME=~/.jdks/temurin-25/Contents/Home
./gradlew test
```

Testcontainers が PostgreSQL のコンテナを自動で起動するため、Docker Desktop の起動が必要。ボード・列・カード・移動・検索の API を、異常系（400 / 404 / 409）を含めて検証している。

## 品質チェック

`./gradlew check`（上の「テスト」と同じ準備が必要）で、テストに加えて、静的解析（コンパイラ警告・Checkstyle・SpotBugs）と画面の lint（ESLint・Stylelint・html-validate）を実行する。Node は Gradle が取得する。PR と `main` への push では、GitHub Actions が同じものを実行する。指摘の一覧と設定は [品質チェック](task-board/docs/07-quality-check.md) を参照。

## API

| メソッド | パス | 内容 |
|---|---|---|
| GET | `/api/boards` | ボード一覧 |
| POST | `/api/boards` | ボード作成（既定の3列つき） |
| GET | `/api/boards/{id}` | ボード・列・カードを取得。`?q=キーワード` で検索 |
| PATCH / DELETE | `/api/boards/{id}` | ボード名の変更 / 削除 |
| POST | `/api/boards/{id}/columns` | 列の追加 |
| PUT | `/api/boards/{id}/columns/order` | 列の並び替え |
| PATCH / DELETE | `/api/columns/{id}` | 列の変更 / 削除 |
| POST | `/api/columns/{id}/cards` | カードの追加 |
| PATCH / DELETE | `/api/cards/{id}` | カードの変更 / 削除 |
| POST | `/api/cards/{id}/move` | カードの移動・並び替え |

エラーは `{"error": "..."}` の形式で、400（入力不正）/ 404（存在しない）/ 409（業務ルール違反）を返す。リクエスト・レスポンスの詳細は [API・処理設計](task-board/docs/06-api-design.md) を参照。

## フォルダ構成

```
.
├── README.md
├── CLAUDE.md                 開発ルール（Git 運用・サーバー起動ルール）
├── scripts/                  起動・バックアップのスクリプト、固定ポート定義（ports.env）
├── .github/                  Issue テンプレート・PR テンプレート
└── task-board/
    ├── backend/              Spring Boot（Gradle・compose.yaml・テスト）
    │   └── src/main/java/com/example/taskboard/
    │       ├── board/ column/ card/   機能ごとの Controller / Service / Repository / DTO
    │       └── common/                例外・エラー応答の共通処理
    ├── frontend/             画面（index.html / style.css / api.js / app.js）
    ├── prototype/            画面プロトタイプ（設計用。本実装とは別）
    └── docs/                 設計文書
```

## 設計文書

要件定義から設計まで、`task-board/docs/` にまとめている。

| 文書 | 内容 |
|---|---|
| [01 要件定義書](task-board/docs/01-requirements.md) | 背景・目的、スコープ、非機能要件、制約、受け入れ基準 |
| [02 機能要件](task-board/docs/02-functional-requirements.md) | 機能一覧（F-01〜F-20）、ユースケース、データ定義 |
| [03 画面設計](task-board/docs/03-screen-design.md) | 画面構成・操作 |
| [04 データベース設計](task-board/docs/04-database-design.md) | ER 図・テーブル定義・制約 |
| [05 技術スタック](task-board/docs/05-tech-stack.md) | 技術選定の理由、使用バージョン、構成、起動方法 |
| [06 API・処理設計](task-board/docs/06-api-design.md) | エンドポイント、入力検証、処理・ドラッグ&ドロップの方式 |
| [07 品質チェック](task-board/docs/07-quality-check.md) | レビューの指摘と対応、導入したチェック |

## 開発ルール

作業は [CLAUDE.md](CLAUDE.md) の運用に従う。

- **Issue 先行**：作業の前に Issue を作る（`.github/ISSUE_TEMPLATE/` の項目に沿って、背景・対応内容・受け入れ条件を書く）
- **ブランチ**：最新の `main` から `<type>/<issue番号>-<slug>` で作る（例：`feat/12-card-order`）。`main` へ直接コミット・push しない
- **コミット**：日本語で要約し、末尾に `Refs #<番号>`
- **Pull Request**：テンプレートに沿って書き、`Closes #<番号>` を含める。マージは明示的な指示があるときだけ行う

## 注意事項

- 学習用のアプリで、認証はない。サーバーと DB は `127.0.0.1` だけで待ち受け、自分のPCからのみ接続できる
- DB の接続情報（ユーザー名・パスワードとも `taskboard`）は開発用の値で、Git に含めている。本番用ではない
- 外部への通信は行わない（インターネット接続なしで動作する）
