# タスクボード 設計書

版: 0.2（ドラフト） / 対応する要件: requirements.md v0.3

## 1. 全体構成

### 1.1 システム構成

```mermaid
flowchart LR
    subgraph PC[自分のPC]
        direction LR
        BR[ブラウザ<br/>HTML / CSS / JavaScript]
        SV[サーバー<br/>Node.js + Express]
        DB[(SQLite<br/>taskboard.db)]
    end
    BR -- "HTTP（JSON）<br/>127.0.0.1:3000" --> SV
    SV -- SQL --> DB
```

- サーバーは、画面のファイル（HTML / CSS / JS）の配信と、REST API の提供を両方行う。
- サーバーは `127.0.0.1` だけで待ち受ける（N-08）。

### 1.2 ファイル構成

```
task-board/
├── package.json
├── server/
│   ├── server.js        起動処理（Express の設定・待ち受け・既定ボードの作成）
│   ├── db.js            DB接続、スキーマの適用、外部キーの有効化
│   ├── schema.sql       テーブル定義（DDL）
│   ├── validate.js      入力の検証
│   └── routes/
│       ├── boards.js    ボードのAPI
│       ├── columns.js   列のAPI
│       └── cards.js     カードのAPI
├── public/              ブラウザへ配信するファイル
│   ├── index.html       画面の骨組み
│   ├── style.css        見た目
│   ├── api.js           サーバーとの通信（fetch）
│   └── app.js           状態管理・描画・イベント
├── data/
│   └── taskboard.db     DBファイル（Gitに含めない）
├── requirements.md      要件定義書
└── design.md            本書
```

- 要件 N-05 に従い、画面とサーバーを分ける。
- 現在の `index.html` / `style.css` / `app.js`（localStorage版）は、`public/` へ移して作り直す。

## 2. 画面設計

### 2.1 ボード画面（ページはこの1つのみ）

```
┌───────────────────────────────────────────────────────────┐
│ タスクボード   [マイボード ▼] [新規ボード][名前変更][削除]   │
├─────────────┬─────────────┬─────────────┬─────────────────┤
│ To Do (2) ⋮ │ Doing (1) ⋮ │ Done (0) ⋮  │ [+ 列を追加]    │
│ ┌─────────┐ │ ┌─────────┐ │             │                 │
│ │[高] 題名 │ │ │[中] 題名 │ │             │                 │
│ │期限 12/20│ │ │期限 12/15│ │             │                 │
│ └─────────┘ │ └─────────┘ │             │                 │
│ ┌─────────┐ │             │             │                 │
│ │[低] 題名 │ │             │             │                 │
│ └─────────┘ │             │             │                 │
│[+ カード追加]│[+ カード追加]│[+ カード追加]│                 │
└─────────────┴─────────────┴─────────────┴─────────────────┘
```

- 列見出しの「⋮」を押すと、「名前変更」「削除」のメニューが出る。
- 列の並び替え（F-18、任意）は、列見出しをドラッグして行う。
- 列が最大数（8列）に達したら、「+ 列を追加」は押せなくする。

### 2.2 ダイアログ

ダイアログはすべて `<dialog>` を使う。3種類を用意する。

**カードダイアログ**（追加・編集で共通）

| 入力欄 | 部品 | 備考 |
|---|---|---|
| タイトル | テキスト | 必須、50文字まで |
| 説明文 | テキストエリア | 500文字まで |
| 優先度 | セレクト | 高 / 中 / 低（初期値は中） |
| 期限 | 日付 | 任意 |

ボタン: 保存 / キャンセル / 削除（編集時のみ表示）

**ボードダイアログ**（作成・名前変更で共通）

| 入力欄 | 部品 | 備考 |
|---|---|---|
| ボード名 | テキスト | 必須、30文字まで |

ボタン: 保存 / キャンセル

**列ダイアログ**（追加・名前変更で共通）

| 入力欄 | 部品 | 備考 |
|---|---|---|
| 列名 | テキスト | 必須、20文字まで |
| 完了列 | チェックボックス | 期限切れの強調対象から外す列にする。初期値はオフ |

ボタン: 保存 / キャンセル

入力エラーは、ダイアログ内の入力欄の下に赤字で表示する。サーバーが返したエラーも同じ場所に出す。

### 2.3 カードの見た目

| 優先度 | 表示 |
|---|---|
| 高 | 赤のラベル「高」 |
| 中 | 黄のラベル「中」 |
| 低 | 灰のラベル「低」 |

色だけに頼らず、ラベルの文字でも区別できるようにする。完了列ではない列のカードで期限が過ぎているものは、期限の文字を赤にして「期限切れ」と併記する。

### 2.4 画面一覧

| 画面・部品 | 種類 | 役割 |
|---|---|---|
| ボード画面 | ページ | ボード選択、列、カードの一覧を表示する。アプリの唯一のページ。 |
| カードダイアログ | モーダル | カードの追加・編集・削除の入口。 |
| ボードダイアログ | モーダル | ボードの作成・名前変更。 |
| 列ダイアログ | モーダル | 列の追加・名前変更。 |
| 削除確認 | ブラウザ標準の確認ダイアログ | カード・ボード・列の削除前に承認を求める。 |
| 通信エラー表示 | 画面上部のバー | サーバーに接続できないときや、予期しないエラーのときに表示する。 |

### 2.5 画面遷移

ページ遷移はなく、ボード画面の上にダイアログが重なる形で遷移する。

```mermaid
stateDiagram-v2
    [*] --> ボード画面: アプリを開く（UC-01）

    ボード画面 --> ボード画面: ボードを切り替える / カードをドラッグ&ドロップ / 列をドラッグ

    ボード画面 --> カードダイアログ: 「+ カード追加」/ カードをクリック
    ボード画面 --> ボードダイアログ: 「新規ボード」/「名前変更」
    ボード画面 --> 列ダイアログ: 「+ 列を追加」/ 列の「名前変更」

    カードダイアログ --> ボード画面: 保存（検証OK）/ キャンセル / Esc
    カードダイアログ --> カードダイアログ: 保存（検証NG）→エラー表示
    ボードダイアログ --> ボード画面: 保存（検証OK）/ キャンセル / Esc
    ボードダイアログ --> ボードダイアログ: 保存（検証NG）→エラー表示
    列ダイアログ --> ボード画面: 保存（検証OK）/ キャンセル / Esc
    列ダイアログ --> 列ダイアログ: 保存（検証NG）→エラー表示

    カードダイアログ --> 削除確認: 「削除」（編集時）
    ボード画面 --> 削除確認: ボードの「削除」/ 列の「削除」

    削除確認 --> ボード画面: 承認（削除を実行）/ 取り消し（ボード・列の場合）
    削除確認 --> カードダイアログ: 取り消し（カードの場合）
```

| 遷移 | 対応ユースケース |
|---|---|
| ボード画面 → カードダイアログ → ボード画面 | UC-02, UC-03 |
| カードダイアログ → 削除確認 → ボード画面 | UC-04 |
| ボード画面内のドラッグ&ドロップ | UC-05, UC-06 |
| ボード画面 ⇄ ボードダイアログ / 削除確認 / ボード切替 | UC-07 |
| ボード画面 ⇄ 列ダイアログ / 削除確認 / 列の並べ替え | UC-08 |

## 3. データ設計

### 3.1 ER図

```mermaid
erDiagram
    BOARDS ||--|{ COLUMNS : "持つ（1つ以上）"
    COLUMNS ||--o{ CARDS : "含む（0枚以上）"

    BOARDS {
        integer id PK "自動採番"
        text name "必須。1〜30文字"
        text created_at "必須。作成日時"
    }
    COLUMNS {
        integer id PK "自動採番"
        integer board_id FK "必須。BOARDS.id"
        text name "必須。1〜20文字"
        integer position "必須。ボード内の表示順（0始まり）"
        integer is_done "必須。完了列なら1。初期値0"
    }
    CARDS {
        integer id PK "自動採番"
        integer column_id FK "必須。COLUMNS.id"
        text title "必須。1〜50文字"
        text description "必須。0〜500文字。初期値は空文字"
        text priority "必須。high / medium / low。初期値medium"
        text due_date "任意。YYYY-MM-DD"
        integer position "必須。列内の表示順（0始まり）"
        text created_at "必須。作成日時"
        text updated_at "必須。更新日時"
    }
```

関係と削除時の動き：

| 関係 | 内容 | 親を削除したとき |
|---|---|---|
| BOARDS 1 — N COLUMNS | 1つのボードが、1つ以上の列を持つ。 | ボードを消すと、その列も一緒に消える（`ON DELETE CASCADE`） |
| COLUMNS 1 — N CARDS | 1つの列が、0枚以上のカードを含む。 | 列を消すと、そのカードも一緒に消える（`ON DELETE CASCADE`） |

- 「カードがある列は削除できない」（F-17）は、DB の制約ではなく **API 側のチェック** で実現する。ボードを削除したときは、列とカードがまとめて消える必要があるため、列からカードへの外部キーを `RESTRICT` にはできない。
- 「ボードは1つ以上」「列は1つ以上」も、APIでチェックする（DBの制約では表せない）。
- 優先度は、別テーブルにせず、`CHECK` 制約で3つの値に限る。値が固定で、追加の予定がなく、別テーブルにしても情報が増えないため。
- `order` は SQL の予約語なので、列名は `position` とする。
- 日時は、SQLite に専用の型がないため、文字列（ISO 8601）で保存する。期限は `YYYY-MM-DD` 形式の文字列で、文字列のまま日付順に比較できる。

### 3.2 テーブル定義（DDL）

`server/schema.sql` に置く内容。

```sql
PRAGMA foreign_keys = ON;   -- 接続のたびに有効にする（SQLiteの既定は無効）

CREATE TABLE IF NOT EXISTS boards (
  id         INTEGER PRIMARY KEY AUTOINCREMENT,
  name       TEXT    NOT NULL CHECK (length(name) BETWEEN 1 AND 30),
  created_at TEXT    NOT NULL DEFAULT (strftime('%Y-%m-%dT%H:%M:%fZ', 'now'))
);

CREATE TABLE IF NOT EXISTS columns (
  id        INTEGER PRIMARY KEY AUTOINCREMENT,
  board_id  INTEGER NOT NULL REFERENCES boards(id) ON DELETE CASCADE,
  name      TEXT    NOT NULL CHECK (length(name) BETWEEN 1 AND 20),
  position  INTEGER NOT NULL CHECK (position >= 0),
  is_done   INTEGER NOT NULL DEFAULT 0 CHECK (is_done IN (0, 1))
);
CREATE INDEX IF NOT EXISTS idx_columns_board ON columns(board_id, position);

CREATE TABLE IF NOT EXISTS cards (
  id          INTEGER PRIMARY KEY AUTOINCREMENT,
  column_id   INTEGER NOT NULL REFERENCES columns(id) ON DELETE CASCADE,
  title       TEXT    NOT NULL CHECK (length(title) BETWEEN 1 AND 50),
  description TEXT    NOT NULL DEFAULT '' CHECK (length(description) <= 500),
  priority    TEXT    NOT NULL DEFAULT 'medium' CHECK (priority IN ('high', 'medium', 'low')),
  due_date    TEXT    CHECK (due_date IS NULL OR due_date GLOB '[0-9][0-9][0-9][0-9]-[0-9][0-9]-[0-9][0-9]'),
  position    INTEGER NOT NULL CHECK (position >= 0),
  created_at  TEXT    NOT NULL DEFAULT (strftime('%Y-%m-%dT%H:%M:%fZ', 'now')),
  updated_at  TEXT    NOT NULL DEFAULT (strftime('%Y-%m-%dT%H:%M:%fZ', 'now'))
);
CREATE INDEX IF NOT EXISTS idx_cards_column ON cards(column_id, position);
```

- DBにも `CHECK` を付けるのは、APIの検証をすり抜けた場合の最後の防御にするため。検証は画面・API・DBの3層で行う。
- 外部キーを有効にする `PRAGMA foreign_keys = ON` は、`db.js` で接続を開くたびに実行する。

### 3.3 データフロー

```mermaid
flowchart LR
    U([利用者])
    subgraph B[ブラウザ]
        direction TB
        UI[画面]
        AP[app.js<br/>状態・描画・イベント]
        AI[api.js<br/>fetch]
    end
    subgraph S[サーバー]
        direction TB
        RT[routes<br/>API]
        VA{validate}
        TX[トランザクション]
    end
    DB[(SQLite)]

    U -- 操作・入力 --> UI --> AP
    AP --> AI -- "リクエスト（JSON）" --> RT --> VA
    VA -- NG --> RT
    VA -- OK --> TX -- SQL --> DB
    DB -- 結果 --> TX --> RT
    RT -- "レスポンス（JSON）<br/>成功 or エラー" --> AI --> AP
    AP -- "描画 / エラー表示" --> UI --> U
```

| 流れ | 内容 |
|---|---|
| 起動 | 画面が `GET /api/boards` でボード一覧を取得 → 先頭のボードを `GET /api/boards/:id` で取得 → 描画 |
| 追加・編集 | 入力 → 画面側の検証 → API → サーバー側の検証 → SQL（トランザクション）→ 成功なら、そのボードを再取得して描画 |
| 削除・移動・並び替え | 操作 → API → SQL（トランザクション）→ 成功なら、そのボードを再取得して描画 |
| 検証エラー | サーバーが 400 とエラー内容を返す → 画面がダイアログ内に表示。DBは変わらない |
| 通信エラー | `fetch` が失敗、または 5xx → 画面上部にエラーバーを表示。画面の内容は変えない |

**更新後は、必ずサーバーから取り直して描画する。** 画面側で `cards` を直接書き換えて描画することはしない。画面の表示が常に「DBの内容」と一致し、画面とDBのずれを防げる。

### 3.4 画面側の状態

- 保持する状態は、`boards`（ボード一覧）と `currentBoard`（選択中のボード。列とカードを含む）の2つだけ。
- 選択中のボードIDは、再読み込みすると先頭に戻る。

## 4. API設計

### 4.1 共通事項

- 通信形式は JSON。パスは `/api` から始める。
- ボードの内容は、1回のリクエスト（`GET /api/boards/:id`）で、列とカードをまとめて返す。画面の再描画に必要なデータを1回で取れるようにするため。
- 更新系のAPIは、成功したら更新後の対象を返す（ボードの表示は別途取り直す）。

| ステータス | 意味 | 使う場面 |
|---|---|---|
| 200 | 成功 | 取得・更新・移動 |
| 201 | 作成 | 追加 |
| 204 | 成功（本文なし） | 削除 |
| 400 | 入力が不正 | 検証エラー。`{"error": "理由"}` を返す |
| 404 | 対象がない | 存在しないID |
| 409 | 状態が許さない | 最後の1つの削除、カードがある列の削除、8列を超える追加、別ボードの列への移動 |
| 500 | サーバーのエラー | 予期しないエラー。内部情報は返さない |

### 4.2 エンドポイント一覧

| メソッド | パス | 内容 | 対応要件 |
|---|---|---|---|
| GET | /api/boards | ボード一覧（id, name）を作成順に返す | F-12 |
| POST | /api/boards | ボード作成。既定の3列も同時に作る（トランザクション） | F-11 |
| GET | /api/boards/:id | ボードと、列、カードをまとめて返す | F-01 |
| PATCH | /api/boards/:id | ボード名の変更 | F-13 |
| DELETE | /api/boards/:id | ボードの削除（列・カードも消える）。最後の1つは409 | F-14 |
| POST | /api/boards/:id/columns | 列の追加（右端へ）。8列を超えると409 | F-15 |
| PUT | /api/boards/:id/columns/order | 列の並び替え。列IDの配列を受け取る（任意） | F-18 |
| PATCH | /api/columns/:id | 列名・完了列の変更 | F-16 |
| DELETE | /api/columns/:id | 列の削除。カードがある、または最後の1列なら409 | F-17 |
| POST | /api/columns/:id/cards | カードの追加（列の末尾へ） | F-02 |
| PATCH | /api/cards/:id | カードの内容の変更 | F-03 |
| DELETE | /api/cards/:id | カードの削除 | F-04 |
| POST | /api/cards/:id/move | カードの移動・並び替え | F-05, F-06 |

### 4.3 主なリクエスト・レスポンス

**GET /api/boards/:id**

```json
{
  "id": 1,
  "name": "マイボード",
  "columns": [
    {
      "id": 1, "name": "To Do", "position": 0, "isDone": false,
      "cards": [
        {
          "id": 10, "title": "レポートを書く", "description": "第3章まで",
          "priority": "high", "dueDate": "2026-12-20", "position": 0,
          "createdAt": "2026-12-13T09:00:00.000Z", "updatedAt": "2026-12-13T09:00:00.000Z"
        }
      ]
    },
    { "id": 2, "name": "Doing", "position": 1, "isDone": false, "cards": [] },
    { "id": 3, "name": "Done",  "position": 2, "isDone": true,  "cards": [] }
  ]
}
```

- DB の列名（`snake_case`）は、レスポンスでは `camelCase` に変換する。
- 列は `position` の昇順、カードも列ごとに `position` の昇順で返す。

**POST /api/columns/:id/cards**（リクエスト）

```json
{ "title": "レポートを書く", "description": "第3章まで", "priority": "high", "dueDate": "2026-12-20" }
```

`description` と `dueDate` は省略可。`priority` を省略すると `medium`。

**POST /api/cards/:id/move**（リクエスト）

```json
{ "columnId": 2, "index": 0 }
```

移動先の列と、その列の中での位置（0始まり）を指定する。列間移動と同じ列内の並び替えは、同じ操作として扱う。

**エラー時のレスポンス**

```json
{ "error": "タイトルを入力してください" }
```

## 5. 入力検証

検証は3か所で行う。サーバー側（validate.js）が最終的な判断になる。

| 層 | 役割 |
|---|---|
| 画面 | 利用者にすぐ知らせるため。空欄や文字数をチェックする。 |
| サーバー（validate.js） | 画面を通らない入力（APIへの直接送信）も含めて、すべて検査する。エラーメッセージを返す。 |
| DB（CHECK・外部キー） | 検証をすり抜けた場合の最後の防御。 |

| 項目 | ルール |
|---|---|
| カードのタイトル | 必須。前後の空白を除いて1〜50文字 |
| カードの説明 | 0〜500文字 |
| 優先度 | high / medium / low のいずれか |
| 期限 | 空、または `YYYY-MM-DD` の実在する日付 |
| ボード名 | 必須。前後の空白を除いて1〜30文字 |
| 列名 | 必須。前後の空白を除いて1〜20文字 |
| 列の数 | 1ボードあたり最大8列 |
| カードの移動 | 移動先の列は、移動元と同じボードの列 |

## 6. 処理設計

### 6.1 サーバー側

| 関数・処理 | 役割 | 対応要件 |
|---|---|---|
| openDb() | DBを開き、外部キーを有効にして `schema.sql` を適用する。ファイルがなければ作る。 | N-07, N-12, N-13 |
| ensureDefaultBoard() | 起動時に、ボードが1つもなければ「マイボード」と既定の3列を作る。 | F-10 |
| createBoard(name) | ボードと既定の3列（To Do / Doing / Done=完了列）を1つのトランザクションで作る。 | F-11, N-12 |
| getBoard(id) | ボード・列・カードを取得し、まとめて返す。 | F-01 |
| deleteColumn(id) | カードの有無と最後の1列かを確認し、削除して `position` を詰め直す。 | F-17 |
| moveCard(id, columnId, index) | 移動元・移動先の `position` を詰め直す。1つのトランザクションで行う。 | F-05, F-06, N-12 |
| deleteCard(id) | 削除して、同じ列の `position` を詰め直す。 | F-04 |

`position` は、並び替えや削除のたびに、影響を受けた列（ボード）の中で0からの連番に振り直す。重複や欠番が残らないようにする（N-12）。

`moveCard` を1つにまとめるのは、列間移動と同列内の並び替えが「移動先の列と位置を指定する」という同じ操作だからである。

SQL は、入力値を `?` のパラメータで渡す（文字列連結をしない）。

### 6.2 画面側

| 関数 | 役割 | 対応要件 |
|---|---|---|
| api.js の各関数 | fetch のラッパー。エラー（400・409・通信失敗）を例外にして呼び出し元へ返す。 | N-07 |
| loadBoard(id) | ボードを取得して `currentBoard` に入れ、`render()` を呼ぶ。 | F-01 |
| render() | `currentBoard` から列とカードを描画し、件数を更新する。文字列は `textContent` で入れ、HTMLとして解釈させない。 | F-01, F-07, F-08, N-08 |
| isOverdue(card, column) | 期限が今日より前で、列が完了列でなければ true | F-08 |
| 各ダイアログの保存処理 | 画面側の検証 → API呼び出し → 成功なら再取得して描画、失敗ならエラーを表示 | F-02〜F-04, F-11〜F-17 |
| showError(message) | 画面上部のエラーバーに表示する。 | N-07 |

## 7. ドラッグ&ドロップの方式

- HTML5 Drag and Drop API（`dragstart` / `dragover` / `drop`）を使う。
- ドラッグ中のカードの id を保持し、ドロップ先の列と、列内のどのカードの前かを計算して `POST /api/cards/:id/move` を呼ぶ。
- ドロップ位置は、カーソルのY座標と各カードの中心位置を比べて決める。
- ドラッグ中は、移動先の列を点線で強調する。
- 列の並び替え（F-18）も同じAPIを使い、カードと列のドラッグが混ざらないよう、ドラッグ中のものの種類を保持して区別する。

## 8. 実装の順序

1. DB：`schema.sql` と `db.js`（テーブルを作り、SQLで直接動作を確認する）
2. サーバー：ボード・列・カードのAPI（検証とトランザクションを含む）。画面なしで、curl で動作を確認する
3. 画面の骨組み：HTML / CSS で、列とカードの静的な見た目を作る
4. 画面とAPIの接続：ボードの表示、カードの追加・編集・削除
5. ボード・列の管理（作成・切替・名前変更・削除）
6. ドラッグ&ドロップ（列間移動 → 同列内の並び替え）
7. 優先度と期限の表示（期限切れの強調）
8. 受け入れ基準でテスト（異常系を含む）

## 9. 設計上の判断メモ

- 描画は毎回全体を作り直す（差分更新はしない）。カード100枚程度なら十分速く、実装も単純になる。
- 更新のあとは、必ずサーバーから取り直して描画する。画面とDBのずれを防ぎ、画面側の状態管理を単純にするため。
- id は DB の自動採番（`AUTOINCREMENT`）にする。localStorage 版のように時刻から作る必要がなくなった。
- 列を別テーブルにしたことで、「カードの所属列を表す `status`」は、`column_id`（外部キー）に置き換わった。
- 「完了列」は、列の名前（"Done"）で判断せず、`is_done` で持たせる。列の名前を変えても、期限切れの判定が壊れないため。
- 認証がないので、サーバーは自分のPCからの接続だけを受け付ける。
