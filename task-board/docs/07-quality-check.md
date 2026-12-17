# タスクボード 品質チェック

版: 0.1 / 親文書: [要件定義書](01-requirements.md) / 実施日: 2026-12-17

バックエンドと画面の実装を、要件定義書・設計書と、各技術の一般的な書き方に照らして確認した結果。今後のレビューで使う観点は、[quality-check スキル](../../.claude/skills/quality-check/SKILL.md)にまとめている。

画面は React などを使わない素の HTML / CSS / JavaScript（要件 N-05）なので、Web 標準と ESLint の推奨ルールを基準にした。

## 1. 総評

3層構成、コンストラクタ注入、record の DTO、パラメータ化した SQL、`innerHTML` を使わない描画、本物の PostgreSQL でのテストなど、基本は一般的な作り方に沿っている。

## 2. 対応した指摘

| 重要度 | 指摘 | 対応 |
|---|---|---|
| 高 | 全例外を拾うハンドラのため、未対応のメソッド・形式（405 / 415）が 500 になった | `ResponseEntityExceptionHandler` を継承。テストを追加 |
| 中 | テストは `postgres:latest`、本番は `postgres:17` だった | `postgres:17` に統一 |
| 中 | ビルド成果物（`task-board/build/`）が Git の管理に残っていた | 管理から外し、`.gitignore` に追加 |
| 中 | `role="button"` のカードが Space キーで開かなかった | Space にも対応 |
| 中 | 列メニューが Esc で閉じず、開閉状態が読み上げられず、再描画でフォーカスを失った。名前変更の後もメニューが残った | Esc、`aria-expanded`、フォーカスの復帰を追加 |
| 中 | ダイアログに読み上げ用の名前がなかった（html-validate） | `aria-labelledby` を追加 |
| 低 | 検索フォームに送信ボタンがなかった（html-validate） | 「検索」ボタンを追加 |
| 低 | 日本語の変換中にも検索が走った | 確定してから検索 |
| 低 | 「ボードがありません」などの文字のコントラストが不足 | 文字色を濃くした |
| 低 | 値を返さない `RowMapper` を使っていた | `RowCallbackHandler` に変更 |
| 低 | 例外クラスに `serialVersionUID` がなかった（コンパイラ警告） | 追加 |
| 低 | CSS の色の書き方、セレクタの順序（Stylelint） | 標準の書き方にそろえた（見た目は変わらない） |
| 低 | 文書と実装のずれ | 要件定義書・画面設計・技術スタック・API設計を更新 |

## 3. 指摘のみ（仕様や構成が変わるため、今回は変えていない）

| 指摘 | 一般的な形 | 現状のままにする理由 |
|---|---|---|
| エラー応答が独自形式 | RFC 9457 `ProblemDetail` | 設計書で決めた形式で、画面もこれを前提にしている |
| `PATCH /api/cards/{id}` が置き換えになっている | 送った項目だけを変える。置き換えは `PUT` | API 仕様の変更になる |
| `priority` が `String` | Java の `enum` | エラー時の応答が変わる |
| `column` / `card` が `board` の record に依存 | 機能ごとの DTO か、共通の置き場所 | 構成の変更になる |
| 201 応答に `Location` がない | 作成した対象の URL を返す | 画面が使わない |
| 並び替えが1行ずつの UPDATE、`position` の採番が同時実行に弱い | 一括更新、ロックや一意制約 | 利用者は1人で、100枚の規模 |
| DB の接続情報が設定ファイルに直書き | 環境変数などで外から渡す | 学習用で、待ち受けは自分の PC のみ |
| JavaScript がグローバル共有で、`app.js` に集中 | ES モジュールに分割 | 変更が大きい |
| 古い応答の破棄が連番方式 | `AbortController` | 現状でも正しく動く |
| 画面の自動テストがない、フォーマッタ未導入 | E2E テスト、Prettier / Spotless | 今回の範囲外 |

## 4. 導入したチェック

`task-board/backend` で `./gradlew check` を実行すると、次のすべてが動く。同じものを GitHub Actions が PR と `main` への push で実行する。

| 対象 | 道具 | 設定 |
|---|---|---|
| バックエンド | `javac -Xlint:all -Werror` | `backend/build.gradle` |
| バックエンド | Checkstyle | `backend/config/checkstyle/checkstyle.xml` |
| バックエンド | SpotBugs | `backend/config/spotbugs/exclude.xml`（除外） |
| 画面 | ESLint（推奨ルール） | `eslint.config.js` |
| 画面 | Stylelint（standard） | `.stylelintrc.json` |
| 画面 | html-validate（推奨ルール） | `.htmlvalidate.json` |

画面の lint に使う Node は、Gradle が `backend/.gradle/` に取得する（PC への導入は不要）。

### 既定から調整した点

| 調整 | 理由 |
|---|---|
| Checkstyle の1行の上限は 140 文字 | 既存のテストコードに 120 文字を超える行があり、折り返すと読みにくくなる |
| Checkstyle の定数名の規則は `log` を許可 | ロガーの慣例 |
| Checkstyle は書式（インデントなど）を検査しない | 書式はフォーマッタの役割で、今回は導入していない |
| SpotBugs は List を持つ DTO の「内部表現の暴露」を除外 | 作った後に書き換えない |
| `-Xlint` の `processing` を除く | 注釈プロセッサを使わないための通知で、不具合ではない |
