package com.example.taskboard.board;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.springframework.jdbc.core.RowCallbackHandler;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class BoardRepository {

	private final JdbcClient jdbc;

	BoardRepository(JdbcClient jdbc) {
		this.jdbc = jdbc;
	}

	List<BoardSummary> findAll() {
		return jdbc.sql("SELECT id, name FROM boards ORDER BY created_at, id")
				.query((rs, n) -> new BoardSummary(rs.getLong("id"), rs.getString("name")))
				.list();
	}

	Optional<BoardDetail> findDetail(long id) {
		return findDetail(id, null);
	}

	/**
	 * ボードと列、カードを返す。keyword があれば、カードはタイトルか説明文に keyword を含むものだけ
	 * （大文字小文字を区別しない部分一致）。列は全て返す。
	 */
	Optional<BoardDetail> findDetail(long id, String keyword) {
		Optional<BoardSummary> board = jdbc.sql("SELECT id, name FROM boards WHERE id = :id")
				.param("id", id)
				.query((rs, n) -> new BoardSummary(rs.getLong("id"), rs.getString("name")))
				.optional();
		if (board.isEmpty()) {
			return Optional.empty();
		}

		// 列ごとのカードを、列IDをキーにまとめる（position 昇順）
		Map<Long, List<BoardDetail.CardView>> cardsByColumn = new LinkedHashMap<>();
		String keywordCondition = keyword == null ? ""
				: " AND (c.title ILIKE :pattern OR c.description ILIKE :pattern)";
		var cardQuery = jdbc.sql("""
				SELECT c.id, c.column_id, c.title, c.description, c.priority, c.due_date,
				       c.position, c.created_at, c.updated_at
				FROM cards c
				JOIN columns col ON col.id = c.column_id
				WHERE col.board_id = :boardId
				""" + keywordCondition + " ORDER BY c.column_id, c.position, c.id")
				.param("boardId", id);
		if (keyword != null) {
			cardQuery = cardQuery.param("pattern", "%" + escapeLike(keyword) + "%");
		}
		cardQuery
				.query((RowCallbackHandler) rs -> {
					cardsByColumn.computeIfAbsent(rs.getLong("column_id"), k -> new ArrayList<>())
							.add(new BoardDetail.CardView(
									rs.getLong("id"),
									rs.getString("title"),
									rs.getString("description"),
									rs.getString("priority"),
									rs.getObject("due_date", LocalDate.class),
									rs.getInt("position"),
									rs.getObject("created_at", OffsetDateTime.class),
									rs.getObject("updated_at", OffsetDateTime.class)));
				});

		List<BoardDetail.ColumnView> columns = jdbc.sql("""
				SELECT id, name, position, is_done
				FROM columns
				WHERE board_id = :boardId
				ORDER BY position, id
				""")
				.param("boardId", id)
				.query((rs, n) -> new BoardDetail.ColumnView(
						rs.getLong("id"),
						rs.getString("name"),
						rs.getInt("position"),
						rs.getBoolean("is_done"),
						cardsByColumn.getOrDefault(rs.getLong("id"), List.of())))
				.list();

		return Optional.of(new BoardDetail(board.get().id(), board.get().name(), columns));
	}

	long insert(String name) {
		return jdbc.sql("INSERT INTO boards (name) VALUES (:name) RETURNING id")
				.param("name", name).query(Long.class).single();
	}

	void insertColumn(long boardId, String name, int position, boolean isDone) {
		jdbc.sql("INSERT INTO columns (board_id, name, position, is_done) VALUES (:b, :n, :p, :d)")
				.param("b", boardId).param("n", name).param("p", position).param("d", isDone).update();
	}

	/** 更新できたら true。対象がなければ false。 */
	boolean rename(long id, String name) {
		return jdbc.sql("UPDATE boards SET name = :name WHERE id = :id")
				.param("id", id).param("name", name).update() > 0;
	}

	void delete(long id) {
		jdbc.sql("DELETE FROM boards WHERE id = :id").param("id", id).update();
	}

	long count() {
		return jdbc.sql("SELECT count(*) FROM boards").query(Long.class).single();
	}

	/** LIKE の特殊文字（\\ % _）を、文字そのものとして扱うためにエスケープする。 */
	private static String escapeLike(String s) {
		return s.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
	}

}
