# タスクボード 技術スタック

版: 0.1（ドラフト） / 親文書: [要件定義書](01-requirements.md) v0.5

## 1. 技術選定

| 領域 | 採用 | 選定理由 | 検討したが採用しなかったもの |
|---|---|---|---|
| 画面 | HTML / CSS / JavaScript（フレームワークなし） | 学習目的のため、状態管理・描画・イベント処理を自分で書いて仕組みを理解する。 | React / Vue：仕組みが隠れて学習目標（フロントエンド基礎）に合わない。 |
| 通信 | REST API（JSON）、ブラウザの fetch | 画面とサーバーの役割を分けて学べる。標準APIで、画面側にライブラリが要らない。 | GraphQL / WebSocket：この規模には過剰。 |
| サーバー | Node.js + Express | 画面と同じJavaScriptで書け、学習の負担が小さい。REST API を簡潔に書ける。 | Python（FastAPI）：言語が増える。サーバー側のフレームワークなし：ルーティングなどの自作が増え、学習の焦点がずれる。 |
| データベース | SQLite | ファイル1つで動き、DBサーバーの導入が不要。SQL・ER設計・外部キー・トランザクションの学習には十分。利用者1人の規模に合う。 | PostgreSQL / MySQL：環境構築（Docker等）の手間が大きい。localStorage：テーブルや関係を持てず、本課題の学習目標に合わない。 |
| DB接続 | better-sqlite3 | Node.js から SQLite を同期的に呼べ、コードが単純。トランザクションも書きやすい。 | ORM（Prisma 等）：SQLが隠れ、SQLを学ぶ目的に合わない。 |
| ドラッグ&ドロップ | HTML5 Drag and Drop API | 標準APIで外部ライブラリが不要。ブラウザの仕組みを学べる。 | SortableJS などのライブラリ：簡単だが、学習目標に反する。 |
| 入力ダイアログ | `<dialog>` 要素 | 標準で、モーダル表示と Esc キーで閉じる動作（N-09）を備える。 | 自作のモーダル：実装が増え、キー操作などの考慮が必要になる。 |
| 実行環境 | 自分のPC（localhost） | 公開・デプロイの手間とセキュリティ要件を省ける。 | クラウド公開：認証・運用の要件が増える（対象外）。 |
| バージョン管理 | Git / GitHub | すでにリポジトリがあり、変更履歴を残せる。 | — |
| 開発環境 | Cursor（エディタ） | 利用中の環境。 | — |

サーバー側のライブラリは、Express と better-sqlite3 の2つだけとする。

## 2. システム構成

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
- サーバーは `127.0.0.1` だけで待ち受ける（N-08）。認証がないため、他の機器からの接続は受け付けない。

## 3. ファイル構成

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
└── docs/                設計文書（本書を含む）
    ├── 01-requirements.md
    ├── 02-functional-requirements.md
    ├── 03-screen-design.md
    ├── 04-database-design.md
    ├── 05-tech-stack.md
    └── 06-api-design.md
```

- 要件 N-05 に従い、画面とサーバーを分ける。
- 現在の `index.html` / `style.css` / `app.js`（localStorage版）は、`public/` へ移して作り直す。

## 4. 実装の順序

1. DB：`schema.sql` と `db.js`（テーブルを作り、SQLで直接動作を確認する）
2. サーバー：ボード・列・カードのAPI（検証とトランザクションを含む）。画面なしで、curl で動作を確認する
3. 画面の骨組み：HTML / CSS で、列とカードの静的な見た目を作る
4. 画面とAPIの接続：ボードの表示、カードの追加・編集・削除
5. ボード・列の管理（作成・切替・名前変更・削除）
6. ドラッグ&ドロップ（列間移動 → 同列内の並び替え）
7. 優先度と期限の表示（期限切れの強調）
8. 受け入れ基準でテスト（異常系を含む）
