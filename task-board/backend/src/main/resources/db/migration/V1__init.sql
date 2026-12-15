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
