# タスクボード データベース設計

版: 0.1（ドラフト） / 親文書: [要件定義書](01-requirements.md) v0.5 / 対応するデータ定義: [機能要件](02-functional-requirements.md) 3章

DBは SQLite（ファイル: `data/taskboard.db`）。選定理由は [技術スタック](05-tech-stack.md) を参照。

## 1. ER図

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

## 2. 関係と削除時の動き

| 関係 | 内容 | 親を削除したとき |
|---|---|---|
| BOARDS 1 — N COLUMNS | 1つのボードが、1つ以上の列を持つ。 | ボードを消すと、その列も一緒に消える（`ON DELETE CASCADE`） |
| COLUMNS 1 — N CARDS | 1つの列が、0枚以上のカードを含む。 | 列を消すと、そのカードも一緒に消える（`ON DELETE CASCADE`） |

## 3. 設計上の判断

- 「カードがある列は削除できない」（F-17）は、DB の制約ではなく **API 側のチェック** で実現する。ボードを削除したときは、列とカードがまとめて消える必要があるため、列からカードへの外部キーを `RESTRICT` にはできない。
- 「ボードは1つ以上」「列は1つ以上」も、APIでチェックする（DBの制約では表せない）。
- 優先度は、別テーブルにせず、`CHECK` 制約で3つの値に限る。値が固定で、追加の予定がなく、別テーブルにしても情報が増えないため。
- `order` は SQL の予約語なので、列名は `position` とする。
- 日時は、SQLite に専用の型がないため、文字列（ISO 8601）で保存する。期限は `YYYY-MM-DD` 形式の文字列で、文字列のまま日付順に比較できる。
- 「完了列」は、列の名前（"Done"）で判断せず、`is_done` で持たせる。列の名前を変えても、期限切れの判定が壊れないため。
- id は DB の自動採番（`AUTOINCREMENT`）にする。localStorage 版のように時刻から作る必要がなくなった。
- 列を別テーブルにしたことで、「カードの所属列を表す `status`」は、`column_id`（外部キー）に置き換わった。

## 4. テーブル定義（DDL）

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

- DBにも `CHECK` を付けるのは、APIの検証をすり抜けた場合の最後の防御にするため。検証は画面・API・DBの3層で行う（[API・処理設計](06-api-design.md) の「入力検証」）。
- 外部キーを有効にする `PRAGMA foreign_keys = ON` は、`db.js` で接続を開くたびに実行する。

## 5. 表示順（position）の扱い

`position` は、並び替えや削除のたびに、影響を受けた列（ボード）の中で0からの連番に振り直す。重複や欠番が残らないようにする（N-12）。複数行にまたがる更新は、1つのトランザクションで行う。
