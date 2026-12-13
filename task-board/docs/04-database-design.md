# タスクボード データベース設計

版: 0.2（ドラフト） / 親文書: [要件定義書](01-requirements.md) v0.6 / 対応するデータ定義: [機能要件](02-functional-requirements.md) 3章

DBは PostgreSQL 17（データベース名: `taskboard`）。スキーマは Flyway で管理する。選定理由は [技術スタック](05-tech-stack.md) を参照。

## 1. ER図

```mermaid
erDiagram
    BOARDS ||--|{ COLUMNS : "持つ（1つ以上）"
    COLUMNS ||--o{ CARDS : "含む（0枚以上）"

    BOARDS {
        bigint id PK "自動採番"
        varchar name "必須。1〜30文字"
        timestamptz created_at "必須。作成日時"
    }
    COLUMNS {
        bigint id PK "自動採番"
        bigint board_id FK "必須。BOARDS.id"
        varchar name "必須。1〜20文字"
        integer position "必須。ボード内の表示順（0始まり）"
        boolean is_done "必須。完了列ならtrue。初期値false"
    }
    CARDS {
        bigint id PK "自動採番"
        bigint column_id FK "必須。COLUMNS.id"
        varchar title "必須。1〜50文字"
        varchar description "必須。0〜500文字。初期値は空文字"
        varchar priority "必須。high / medium / low。初期値medium"
        date due_date "任意"
        integer position "必須。列内の表示順（0始まり）"
        timestamptz created_at "必須。作成日時"
        timestamptz updated_at "必須。更新日時"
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
- 真偽値は `boolean`（SQLite時代の 0/1 ではない）。
- `order` は SQL の予約語なので、列名は `position` とする。
- 日時は `timestamptz`（タイムゾーン付き）、期限は `date` で保存する。PostgreSQL に専用の型があるため、形式の `CHECK` は不要で、日付として正しいことをDBが保証する。APIでは ISO 8601 の文字列で入出力する。
- 「完了列」は、列の名前（"Done"）で判断せず、`is_done` で持たせる。列の名前を変えても、期限切れの判定が壊れないため。
- id は DB の自動採番（`GENERATED ALWAYS AS IDENTITY`）にする。localStorage 版のように時刻から作る必要がなくなった。
- 列を別テーブルにしたことで、「カードの所属列を表す `status`」は、`column_id`（外部キー）に置き換わった。

## 4. テーブル定義（DDL）

`src/main/resources/db/migration/V1__init.sql` に置く内容（Flyway が起動時に適用する）。

```sql
CREATE TABLE boards (
  id         bigint      GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  name       varchar(30) NOT NULL CHECK (char_length(name) BETWEEN 1 AND 30),
  created_at timestamptz NOT NULL DEFAULT now()
);

CREATE TABLE columns (
  id        bigint      GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  board_id  bigint      NOT NULL REFERENCES boards(id) ON DELETE CASCADE,
  name      varchar(20) NOT NULL CHECK (char_length(name) BETWEEN 1 AND 20),
  position  integer     NOT NULL CHECK (position >= 0),
  is_done   boolean     NOT NULL DEFAULT false
);
CREATE INDEX idx_columns_board ON columns(board_id, position);

CREATE TABLE cards (
  id          bigint       GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  column_id   bigint       NOT NULL REFERENCES columns(id) ON DELETE CASCADE,
  title       varchar(50)  NOT NULL CHECK (char_length(title) BETWEEN 1 AND 50),
  description varchar(500) NOT NULL DEFAULT '',
  priority    varchar(6)   NOT NULL DEFAULT 'medium' CHECK (priority IN ('high', 'medium', 'low')),
  due_date    date,
  position    integer      NOT NULL CHECK (position >= 0),
  created_at  timestamptz  NOT NULL DEFAULT now(),
  updated_at  timestamptz  NOT NULL DEFAULT now()
);
CREATE INDEX idx_cards_column ON cards(column_id, position);
```

- DBにも `CHECK` を付けるのは、APIの検証をすり抜けた場合の最後の防御にするため。検証は画面・API・DBの3層で行う（[API・処理設計](06-api-design.md) の「入力検証」）。
- PostgreSQL は外部キーが常に有効なので、SQLite のような設定は要らない。
- `columns` は PostgreSQL で予約語ではないが、`position` と並べて紛らわしければ、将来 `board_columns` へ改名してもよい（現時点では見送り）。

## 5. 表示順（position）の扱い

`position` は、並び替えや削除のたびに、影響を受けた列（ボード）の中で0からの連番に振り直す。重複や欠番が残らないようにする（N-12）。複数行にまたがる更新は、Service 層の `@Transactional` で、1つのトランザクションにまとめる。
