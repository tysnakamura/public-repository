# タスクボード 技術スタック

版: 0.5（ドラフト） / 親文書: [要件定義書](01-requirements.md) v0.7

## 1. 指定された前提

| 項目 | 指定 |
|---|---|
| バックエンド | Java + Spring Boot |
| データベース | PostgreSQL |
| Next.js | 今回は対象外（画面は引き続きフレームワークなしの HTML / CSS / JavaScript） |
| その他のツール | 上記に合わせて選定する（本書の選定） |

## 2. 技術選定

| 領域 | 採用 | 選定理由 | 検討したが採用しなかったもの |
|---|---|---|---|
| 言語 | Java 25（LTS） | 最新のLTS（2025年9月リリース、Temurin のサポートは2033年9月まで）。record や switch 式でDTOを短く書ける。 | Java 21：1つ前のLTS。動くが、新規なら最新を選ぶ。Java 17：Oracle の Premier サポートが2026年9月で終了済み。 |
| フレームワーク | Spring Boot 4.2.0 + Spring Web MVC（`spring-boot-starter-webmvc`） | 指定。REST API・静的ファイルの配信・設定・テストが1つにまとまる。 | WebFlux：非同期処理は、利用者1人の規模に過剰。Spring Boot 4.1 / 4.0：1つ前・2つ前の系統。4.0 は OSS サポートが2026年12月末で終了する。 |
| ビルド | Gradle（Groovy DSL、Gradle Wrapper 同梱） | Spring Initializr の既定に近く、設定が短い。Wrapper により、Gradle を別途入れなくてよい。 | Maven：Java の標準的な構成だが、XML の設定が長い。Kotlin DSL：型補完は効くが、Kotlin の構文の学習が増える。 |
| 画面 | HTML / CSS / JavaScript（フレームワークなし） | 学習目的のため、状態管理・描画・イベント処理を自分で書く。Next.js は今回対象外。画面は Spring Boot が静的ファイルとして配信する。 | Next.js / React / Vue：対象外・または仕組みが隠れる。 |
| 通信 | REST API（JSON）、ブラウザの fetch | 画面とサーバーの役割を分けて学べる。画面側にライブラリが要らない。JSON の変換は Spring Boot 同梱の Jackson が行う。 | GraphQL / WebSocket：この規模には過剰。 |
| データベース | PostgreSQL 17 | 指定。本格的なRDBMSで、外部キー・トランザクション・`CHECK`・日付型など、設計書のDB設計をそのまま表現できる。 | SQLite：前版の採用。PostgreSQL の指定により不採用。 |
| DBの起動 | Docker Compose（`compose.yaml`） | PostgreSQL をPCに直接入れず、コマンド1つで起動・破棄できる。接続情報をファイルで共有できる。 | Homebrew での直接導入：PCの環境が汚れ、バージョンの再現性が低い。 |
| DBアクセス | Spring JDBC（`JdbcClient`） | SQL を自分で書くため、SQL・外部キー・トランザクションの学習目標に合う。`position` の振り直しなど、複数行の更新も SQL で明示できる。 | JPA / Hibernate：SQL が隠れ、`position` の一括更新も書きにくい。MyBatis：設定ファイルが増える。 |
| スキーマ管理 | Flyway | テーブル定義を `V1__init.sql` のように版管理し、起動時に自動適用する（N-13）。 | `schema.sql` の自動実行：変更履歴が残らない。Liquibase：この規模には設定が重い。 |
| 入力検証 | Jakarta Bean Validation（`spring-boot-starter-validation`） | `@NotBlank` `@Size` などをDTOに宣言でき、検証ルールが一覧しやすい。違反は 400 に変換する。 | 手書きの検証：漏れやすく、メッセージの形式がばらつく。 |
| DB接続プール | HikariCP | Spring Boot の標準。追加の設定が要らない。 | — |
| テスト | JUnit 6 + Spring Boot Test + Testcontainers（PostgreSQL） | 本物の PostgreSQL をテスト時だけ起動して検証でき、SQL や制約の誤りを検出できる。受け入れ基準の異常系も自動化できる。 | H2 などの組み込みDB：PostgreSQL と挙動が違い、制約や SQL の差で本番との食い違いが出る。 |
| ドラッグ&ドロップ | HTML5 Drag and Drop API | 標準APIで外部ライブラリが不要。ブラウザの仕組みを学べる。 | SortableJS：簡単だが、学習目標に反する。 |
| 入力ダイアログ | `<dialog>` 要素 | 標準で、モーダル表示と Esc キーで閉じる動作（N-09）を備える。 | 自作のモーダル：実装が増える。 |
| 実行環境 | 自分のPC（localhost） | 公開・デプロイの手間とセキュリティ要件を省ける。 | クラウド公開：認証・運用の要件が増える（対象外）。 |
| 静的解析・lint | Checkstyle / SpotBugs / ESLint / Stylelint / html-validate | `./gradlew check` でまとめて実行する（[品質チェック](07-quality-check.md)）。画面の lint は開発時だけの依存で、配信する画面に外部ライブラリは入らない（N-05・N-10）。 | Prettier / Spotless（書式の自動整形）：今回は導入しない。 |
| バージョン管理 | Git / GitHub | すでにリポジトリがあり、変更履歴を残せる。 | — |
| 開発環境 | Cursor（エディタ）+ JDK 25 + Docker Desktop | 利用中の環境に、Java の実行とDBの起動に必要なものを足す。 | — |

- Spring Boot に公式の LTS は無く、マイナー系統ごとに OSS サポート期間がある（4.2 は2027年12月末まで）。プロジェクト作成時点（2026年12月）の最新の安定版 4.2.0 を使う。本書の採用判断は、版が上がっても変わらない。
- Java の LTS は 17 / 21 / 25（次は2027年9月の 29）。JDK は Eclipse Temurin 25 を `~/.jdks/temurin-25` に置き、`JAVA_HOME` で指定する。
- ライブラリは、Spring Web・Validation・JDBC・Flyway・PostgreSQL JDBC ドライバ・Actuator（起動確認用の health）・（テスト用）Testcontainers に絞る。Lombok などの追加ライブラリは入れない（DTOは record で足りる）。
- Spring Data JPA は採用しないので、依存に含めない。含めると接続設定やDDLの自動生成が混ざり、Flyway と二重管理になる。

### 2.1 使用バージョン一覧（実装で確定した版）

2026年12月15日時点で、`build.gradle`・`compose.yaml`・Gradle Wrapper と、`./gradlew dependencies` の解決結果から確認した版。

#### バックエンド・ビルド

| 区分 | 技術 | バージョン | 確認元 |
|---|---|---|---|
| 言語 | Java（Eclipse Temurin） | 25（LTS。実行確認は 25.0.5.1） | `build.gradle` の toolchain |
| ビルド | Gradle（Wrapper） | 9.9.4（Groovy 4.0.33） | `gradle-wrapper.properties` |
| フレームワーク | Spring Boot | 4.2.0 | `build.gradle`（plugin） |
| フレームワーク | Spring Framework（Spring Web MVC） | 7.1.0 | Boot 4.2.0 が管理 |
| Webサーバー | Apache Tomcat（組み込み） | 11.0.27 | Boot が管理 |
| 依存管理 | io.spring.dependency-management | 1.1.7 | `build.gradle`（plugin） |
| DBアクセス | Spring JDBC（`JdbcClient`） | 7.1.0（Spring Framework に同梱） | Boot が管理 |
| 接続プール | HikariCP | 7.1.0 | Boot が管理 |
| スキーマ管理 | Flyway（`flyway-core` / `flyway-database-postgresql`） | 12.11.0 | Boot が管理 |
| DBドライバ | PostgreSQL JDBC Driver | 42.7.14 | Boot が管理 |
| 入力検証 | Jakarta Bean Validation API / Hibernate Validator | 3.1.1 / 9.1.6.Final | Boot が管理 |
| JSON | Jackson（`tools.jackson`） | 3.1.8 | Boot が管理 |

#### テスト

| 技術 | バージョン | 確認元 |
|---|---|---|
| JUnit Jupiter | 6.1.3 | Boot が管理 |
| Mockito | 5.24.0 | Boot が管理 |
| AssertJ | 3.27.7 | Boot が管理 |
| Testcontainers（`testcontainers-junit-jupiter` / `-postgresql`） | 2.0.5 | Boot が管理 |

#### データベース・実行環境

| 技術 | バージョン | 確認元 |
|---|---|---|
| PostgreSQL | 17（Docker イメージ `postgres:17`。マイナー版は pull 時点の最新） | `compose.yaml` |
| Docker Compose ファイル | Compose Specification（`version:` 行なし）。プロジェクト名 `task-board` | `compose.yaml` |
| OS | macOS（開発PC） | 要件 N-04 |
| ブラウザ | Chrome 最新版（画面幅 1024px 以上） | 要件 N-04 |

#### フロントエンド

| 技術 | バージョン | 備考 |
|---|---|---|
| HTML / CSS / JavaScript | ブラウザ標準（Chrome 最新版の対応範囲） | ビルドなし。`task-board/package.json` は lint ツール（開発時のみ）用 |
| 外部ライブラリ・CDN | なし | N-05・N-10（オフライン動作）による |
| ブラウザ標準API | fetch、HTML5 Drag and Drop、`<dialog>` | 追加導入なし |

- Spring Boot の BOM が管理する版は、`build.gradle` に版を書いていない。Boot の版を上げると連動して変わるため、更新時は本表も見直す。
- 版を書いて固定しているのは、Spring Boot（4.2.0）、`io.spring.dependency-management`（1.1.7）、Java toolchain（25）、Gradle Wrapper（9.9.4）、PostgreSQL イメージ（17）の5つ。
- 実際の解決結果の確認：`cd task-board/backend && ./gradlew dependencies --configuration runtimeClasspath`（テスト用は `testRuntimeClasspath`）。

## 3. システム構成

```mermaid
flowchart LR
    subgraph PC[自分のPC]
        direction LR
        BR[ブラウザ<br/>HTML / CSS / JavaScript]
        SV[サーバー<br/>Java 25 + Spring Boot]
        subgraph DK[Docker]
            DB[(PostgreSQL 17<br/>taskboard)]
        end
    end
    BR -- "HTTP（JSON）<br/>127.0.0.1:8080" --> SV
    SV -- "SQL（JDBC）<br/>127.0.0.1:5432" --> DB
```

- サーバーは、画面のファイル（HTML / CSS / JS）の配信と、REST API の提供を両方行う。画面のファイルは `frontend/` に置く（Gradle がビルド時に `static/` へコピーして配信する）。
- サーバーは `server.address=127.0.0.1` で、自分のPCからの接続だけを受け付ける（N-08）。
- DBのポートも `127.0.0.1:5432` にだけ公開する（`compose.yaml` で `127.0.0.1:5432:5432` と指定）。
- 接続情報（ユーザー名・パスワード）は開発用の値とし、`application.yaml` と `compose.yaml` に書く。本番用ではないため、Gitに含めてよい。

## 4. アーキテクチャ（サーバー内の層）

```mermaid
flowchart LR
    C[Controller<br/>HTTPの入出力・検証] --> S[Service<br/>業務ルール・トランザクション]
    S --> R[Repository<br/>SQL]
    R --> DB[(PostgreSQL)]
```

| 層 | 役割 | 備考 |
|---|---|---|
| Controller | リクエストの受け取り、DTOの検証、ステータスコードの決定 | `@RestController` |
| Service | 「カードがある列は削除できない」などの業務ルール、`position` の振り直し。トランザクションの単位 | `@Service` + `@Transactional` |
| Repository | SQL の実行。結果を record へ変換する | `JdbcClient` を使う |
| 例外処理 | 業務エラーを 400 / 404 / 409 に変換し、`{"error": "..."}` で返す | `@RestControllerAdvice` |

## 5. ファイル構成

```
task-board/
├── backend/                        バックエンド（Gradle コマンドはここで実行）
│   ├── build.gradle / settings.gradle  ビルド設定（frontend/ を static/ にコピーする設定を含む）
│   ├── gradlew / gradlew.bat / gradle/ Gradle Wrapper
│   ├── compose.yaml                PostgreSQL の起動定義
│   └── src/
│       ├── main/
│       │   ├── java/com/example/taskboard/
│       │   │   ├── TaskBoardApplication.java   起動クラス
│       │   │   ├── board/                      ボード（Controller / Service / Repository / DTO）
│       │   │   ├── column/                     列
│       │   │   ├── card/                       カード
│       │   │   └── common/                     例外・エラー応答の共通処理
│       │   └── resources/
│       │       ├── application.yaml            接続情報・待ち受け設定
│       │       ├── application-dev.yaml        dev: テストデータを投入する設定
│       │       └── db/
│       │           ├── migration/V1__init.sql          テーブル定義（Flyway）
│       │           └── dev/V1000__dev_test_data.sql    テストデータ（dev のみ）
│       └── test/java/com/example/taskboard/    テスト（Testcontainers）
├── frontend/                       画面（ビルド時に static/ へコピーされ、Spring Boot が配信）
│   ├── index.html                  画面の骨組み
│   ├── style.css                   見た目
│   ├── api.js                      サーバーとの通信（fetch）
│   └── app.js                      状態管理・描画・イベント
├── prototype/                      画面プロトタイプ（設計用。本実装とは別）
└── docs/                           設計文書（本書を含む）

（リポジトリ直下の scripts/ に、固定ポートで起動するスクリプトがある）
```

- 要件 N-05 に従い、画面（`frontend/`）とサーバー（`backend/`）を別のフォルダに分ける。
- パッケージ名は `com.example.taskboard`。
- 旧ルート直下の localStorage 版 `index.html` / `style.css` / `app.js` は削除済み（`frontend/` に作り直した）。

## 6. 起動方法

```
scripts/start-backend.sh  # PostgreSQL の起動 → 8080 を空ける → サーバー起動（Flyway がテーブルを作る）
```

ブラウザで `http://127.0.0.1:8080` を開く。DBとサーバーがコマンド1つで起動する（N-13）。バックアップの方法は、リポジトリの README を参照。

### テストデータ付きで起動して、読み取りAPIを確認する

```
scripts/start-backend.sh dev   # dev: テストデータ（db/dev/V1000__dev_test_data.sql）を投入して起動
curl http://127.0.0.1:8080/api/boards                      # ボード一覧
curl http://127.0.0.1:8080/api/boards/{id}                 # 列・カードを含むボード（{id} は一覧で確認）
```

- テストデータは `dev` プロファイルのときだけ Flyway が投入する。通常起動（プロファイルなし）では入らない。
- 一度投入したデータは、DBを作り直す（`docker compose down -v`）まで残る。

### DB接続の確認

```
curl http://127.0.0.1:8080/actuator/health          # "db":{"status":"UP"} ならサーバー経由でDBに接続できている
docker compose exec postgres psql -U taskboard -d taskboard -c '\dt'   # boards / columns / cards ができている
```

- `/actuator/health` は動作確認用に `health` だけを公開している（`application.yaml` の `management`）。
- `docker` コマンドが見つからない場合は Docker Desktop を起動し、PATH に `/Applications/Docker.app/Contents/Resources/bin` を加える。
- `java` が見つからない場合は `JAVA_HOME` に JDK 25 を指定する（例：`~/.jdks/temurin-25/Contents/Home`）。

## 7. 実装の順序

1. 土台：Spring Initializr でプロジェクトを作成し、サーバーが起動することを確認する（完了）。続けて、`compose.yaml` で PostgreSQL を起動してDBに接続できることを確認する
2. DB：`V1__init.sql` を書き、Flyway でテーブルを作る。SQLで直接動作を確認する
3. サーバー：ボード・列・カードのAPI（検証とトランザクションを含む）。画面なしで、curl とテストで動作を確認する
4. 画面の骨組み：`frontend/` に、列とカードの静的な見た目を作る（`prototype/` を元にする）（完了。読み取り表示と合わせて実装済み）
5. 画面とAPIの接続：ボードの表示（完了。`GET /api/boards`・`/api/boards/{id}` の結果を描画、エラーバー表示）、カードの追加・編集・削除（完了。`POST /api/columns/{id}/cards`・`PATCH /api/cards/{id}`・`DELETE /api/cards/{id}` と、画面のカードダイアログ）
6. ボード・列の管理（作成・切替・名前変更・削除）（完了。起動時の既定ボード作成、ボード・列のAPIと画面のダイアログ・列メニュー。列の並び替え F-18 は、後の手順7で実装）
7. ドラッグ&ドロップ（列間移動 → 同列内の並び替え）（カードの移動・並び替えは完了。`POST /api/cards/{id}/move` と画面のドラッグ&ドロップ。表示順の切替 F-19 は完了（画面のみ）。列の並び替え F-18 も完了。`PUT /api/boards/{id}/columns/order` と列見出しのドラッグ）
8. 優先度・期限の表示（期限切れの強調）、表示の並び順（F-19）
9. 受け入れ基準でテスト（異常系を含む）。API は自動テストがある。画面の自動テストはなく、操作して確認する

## 8. 追加機能

- カード検索（F-20）：`GET /api/boards/{id}?q=...` と、ヘッダーの検索ボックス。検索結果もボード画面として表示する。

## 9. ポートの固定

- ポートは固定（バックエンド 8080、PostgreSQL 5432）。競合時は別ポートに逃げず、使用中のプロセスを停止して既定ポートで起動する（`scripts/free-port.sh`）。
- 起動は `scripts/start-backend.sh` / `scripts/start-db.sh` を使う。直接起動やポート変更は、`.claude/hooks/block-port-override.sh` が Claude Code 上でブロックする。
