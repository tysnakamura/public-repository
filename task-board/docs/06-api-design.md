# タスクボード API・処理設計

版: 0.3（ドラフト） / 親文書: [要件定義書](01-requirements.md) v0.6

画面とサーバーの間の通信（REST API）、入力検証、処理の分担、ドラッグ&ドロップの方式を定める。

## 1. データフロー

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
        RT[Controller<br/>API]
        VA{検証<br/>Bean Validation}
        TX[Service<br/>トランザクション]
    end
    DB[(PostgreSQL)]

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

### 画面側の状態

- 保持する状態は、`boards`（ボード一覧）と `currentBoard`（選択中のボード。列とカードを含む）の2つだけ。
- 選択中のボードIDは、再読み込みすると先頭に戻る。

## 2. API設計

### 2.1 共通事項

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

### 2.2 エンドポイント一覧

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

### 2.3 主なリクエスト・レスポンス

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

**PATCH /api/cards/:id** は、`title` `description` `dueDate` を送られた値で置き換える（`description` を省略すると空、`dueDate` を省略または `null` にすると期限なし）。`priority` を省略すると現在の値のまま。検証は追加と同じ。

**PATCH /api/columns/:id** は、`name` を置き換え、`isDone` を省略すると現在の値のまま。**DELETE /api/columns/:id** は、カードがある列と最後の1列を 409 にし、削除後は残りの列の `position` を0からの連番に振り直す。**DELETE /api/boards/:id** は、最後の1つを 409 にする。

**PUT /api/boards/:id/columns/order** は `{ "columnIds": [3, 1, 2] }` のように、そのボードの全ての列のIDを新しい順に1回ずつ受け取り、`position` を0からの連番に振り直す。過不足・重複・別のボードの列は 400、存在しないボードは 404。応答は新しい順の列（カードなし）。

**POST /api/cards/:id/move**（リクエスト）

```json
{ "columnId": 2, "index": 0 }
```

移動先の列と、その列の中での位置（0始まり）を指定する。列間移動と同じ列内の並び替えは、同じ操作として扱う。

`index` は「移動するカード自身を除いた」移動先の並びでの位置。省略、または件数以上の値は末尾になる。移動先（別の列から来たときは移動元も）の `position` は、1つのトランザクションで0からの連番に振り直す。別のボードの列は409、存在しないカード・列は404、`columnId` なし・`index` が負は400。応答は移動後のカード。

**エラー時のレスポンス**

```json
{ "error": "タイトルを入力してください" }
```

## 3. 入力検証

検証は3か所で行う。サーバー側が最終的な判断になる。

| 層 | 役割 |
|---|---|
| 画面 | 利用者にすぐ知らせるため。空欄や文字数をチェックする。 |
| サーバー（Bean Validation + Service） | 画面を通らない入力（APIへの直接送信）も含めて、すべて検査する。形式・文字数は、リクエストの record に付けた `@NotBlank` `@Size` などで、列数・同一ボードかどうかは Service で検査する。違反は 400 / 409 のエラー応答にする。 |
| DB（CHECK・外部キー） | 検証をすり抜けた場合の最後の防御。（[データベース設計](04-database-design.md)） |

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

## 4. 処理設計

### 4.1 サーバー側

| クラス・メソッド | 役割 | 対応要件 |
|---|---|---|
| Flyway（起動時に自動） | `V1__init.sql` を適用して、テーブルがなければ作る。DBに接続できなければ起動に失敗し、理由をログに出す。 | N-07, N-12, N-13 |
| ensureDefaultBoard()（`ApplicationRunner`） | 起動時に、ボードが1つもなければ「マイボード」と既定の3列を作る。 | F-10 |
| BoardService.createBoard(name) | ボードと既定の3列（To Do / Doing / Done=完了列）を1つのトランザクションで作る。 | F-11, N-12 |
| BoardService.getBoard(id) | ボード・列・カードを取得し、まとめて返す。 | F-01 |
| ColumnService.deleteColumn(id) | カードの有無と最後の1列かを確認し、削除して `position` を詰め直す。 | F-17 |
| CardService.moveCard(id, columnId, index) | 移動元・移動先の `position` を詰め直す。1つのトランザクション（`@Transactional`）で行う。 | F-05, F-06, N-12 |
| CardService.deleteCard(id) | 削除して、同じ列の `position` を詰め直す。 | F-04 |

- `position` の振り直しの方針は [データベース設計](04-database-design.md) 5章を参照。
- `moveCard` を1つにまとめるのは、列間移動と同列内の並び替えが「移動先の列と位置を指定する」という同じ操作だからである。
- SQL は、入力値を `JdbcClient` のパラメータ（`:name` 形式）で渡す（文字列連結をしない）。
- エラー応答は `@RestControllerAdvice` で一括して作り、`{"error": "理由"}` の形にする。

### 4.2 画面側

| 関数 | 役割 | 対応要件 |
|---|---|---|
| api.js の各関数 | fetch のラッパー。エラー（400・409・通信失敗）を例外にして呼び出し元へ返す。 | N-07 |
| loadBoard(id) | ボードを取得して `currentBoard` に入れ、`render()` を呼ぶ。 | F-01 |
| render() | `currentBoard` から列とカードを描画し、件数を更新する。文字列は `textContent` で入れ、HTMLとして解釈させない。 | F-01, F-07, F-08, N-08 |
| isOverdue(card, column) | 期限が今日より前で、列が完了列でなければ true | F-08 |
| 各ダイアログの保存処理 | 画面側の検証 → API呼び出し → 成功なら再取得して描画、失敗ならエラーを表示 | F-02〜F-04, F-11〜F-17 |
| showError(message) | 画面上部のエラーバーに表示する。 | N-07 |

## 5. ドラッグ&ドロップの方式

- HTML5 Drag and Drop API（`dragstart` / `dragover` / `drop`）を使う。
- ドラッグ中のカードの id を保持し、ドロップ先の列と、列内のどのカードの前かを計算して `POST /api/cards/:id/move` を呼ぶ。
- ドロップ位置は、カーソルのY座標と各カードの中心位置を比べて決める。
- ドラッグ中は、移動先の列を点線で強調する。
- 並び順の切り替え（F-19）は表示だけの機能で、APIは追加しない。画面側が、取得したカードを描画する直前に並べ替える（優先度順・期限順）。`position` は変えず、並び順の選択も保存しない。「手動」以外の間にカードを別の列へ移したときは、`index` を指定せず移動先の列の末尾として `move` を呼ぶ。
- 列の並び替え（F-18）は `PUT /api/boards/:id/columns/order` を使い、カードと列のドラッグが混ざらないよう、ドラッグ中のものの種類を保持して区別する。

## 6. 設計上の判断メモ

- 描画は毎回全体を作り直す（差分更新はしない）。カード100枚程度なら十分速く、実装も単純になる。
- 更新のあとは、必ずサーバーから取り直して描画する。画面とDBのずれを防ぎ、画面側の状態管理を単純にするため。
- 認証がないので、サーバーは自分のPCからの接続だけを受け付ける。
