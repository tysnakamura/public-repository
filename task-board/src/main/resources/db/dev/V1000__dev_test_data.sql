-- 開発・動作確認用のテストデータ（dev プロファイルのときだけ適用される）。
-- カードは position の順とは違う順で INSERT し、API が position 昇順で返すことを確認できるようにしている。
DO $$
DECLARE
  b1 bigint; b2 bigint;
  todo bigint; doing bigint; done bigint; backlog bigint; shopping bigint;
BEGIN
  INSERT INTO boards (name) VALUES ('マイボード') RETURNING id INTO b1;
  INSERT INTO boards (name) VALUES ('プライベート') RETURNING id INTO b2;

  INSERT INTO columns (board_id, name, position, is_done) VALUES (b1, 'To Do', 0, false) RETURNING id INTO todo;
  INSERT INTO columns (board_id, name, position, is_done) VALUES (b1, 'Done', 2, true) RETURNING id INTO done;
  INSERT INTO columns (board_id, name, position, is_done) VALUES (b1, 'Doing', 1, false) RETURNING id INTO doing;

  INSERT INTO cards (column_id, title, description, priority, due_date, position) VALUES
    (todo,  '請求書を送る',       '',                   'low',    NULL,         2),
    (todo,  'レポートを書く',     '第3章まで',          'high',   '2026-12-20', 0),
    (todo,  '歯医者を予約する',   '来週の平日午後',     'medium', '2026-12-25', 1),
    (doing, 'APIの設計書を読む',  '06-api-design.md',   'high',   '2026-12-15', 0),
    (doing, 'READ APIを実装する', 'ボード・列・カード', 'medium', '2026-12-18', 1),
    (done,  '要件定義を確定する', '',                   'high',   '2026-12-10', 0);

  INSERT INTO columns (board_id, name, position, is_done) VALUES (b2, '買いたい', 0, false) RETURNING id INTO backlog;
  INSERT INTO columns (board_id, name, position, is_done) VALUES (b2, '購入済み', 1, true) RETURNING id INTO shopping;

  INSERT INTO cards (column_id, title, description, priority, due_date, position) VALUES
    (backlog,  'モニターアーム', '27インチ対応',  'medium', NULL,         0),
    (shopping, 'キーボード',     '',              'low',    '2026-12-01', 0);
END $$;
