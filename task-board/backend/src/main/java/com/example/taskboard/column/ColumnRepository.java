package com.example.taskboard.column;

import java.util.List;
import java.util.Optional;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import com.example.taskboard.board.BoardDetail.ColumnView;

@Repository
class ColumnRepository {

	private final JdbcClient jdbc;

	ColumnRepository(JdbcClient jdbc) {
		this.jdbc = jdbc;
	}

	boolean boardExists(long boardId) {
		return jdbc.sql("SELECT EXISTS (SELECT 1 FROM boards WHERE id = :id)")
				.param("id", boardId).query(Boolean.class).single();
	}

	long countByBoard(long boardId) {
		return jdbc.sql("SELECT count(*) FROM columns WHERE board_id = :b")
				.param("b", boardId).query(Long.class).single();
	}

	long countCards(long columnId) {
		return jdbc.sql("SELECT count(*) FROM cards WHERE column_id = :c")
				.param("c", columnId).query(Long.class).single();
	}

	/** 右端（末尾）に追加する。 */
	long insert(long boardId, String name, boolean isDone) {
		return jdbc.sql("""
				INSERT INTO columns (board_id, name, position, is_done)
				VALUES (:b, :name, (SELECT COALESCE(MAX(position) + 1, 0) FROM columns WHERE board_id = :b), :done)
				RETURNING id
				""")
				.param("b", boardId).param("name", name).param("done", isDone)
				.query(Long.class).single();
	}

	void update(long id, String name, boolean isDone) {
		jdbc.sql("UPDATE columns SET name = :name, is_done = :done WHERE id = :id")
				.param("id", id).param("name", name).param("done", isDone).update();
	}

	Optional<Long> findBoardId(long id) {
		return jdbc.sql("SELECT board_id FROM columns WHERE id = :id").param("id", id).query(Long.class).optional();
	}

	List<Long> findIdsByBoard(long boardId) {
		return jdbc.sql("SELECT id FROM columns WHERE board_id = :b ORDER BY position, id")
				.param("b", boardId).query(Long.class).list();
	}

	void setPosition(long id, int position) {
		jdbc.sql("UPDATE columns SET position = :p WHERE id = :id").param("p", position).param("id", id).update();
	}

	void delete(long id) {
		jdbc.sql("DELETE FROM columns WHERE id = :id").param("id", id).update();
	}

	/** ボード内の列の position を、現在の順序のまま0からの連番に振り直す。 */
	void renumber(long boardId) {
		jdbc.sql("""
				UPDATE columns SET position = ranked.rn - 1
				FROM (SELECT id, ROW_NUMBER() OVER (ORDER BY position, id) AS rn
				      FROM columns WHERE board_id = :b) ranked
				WHERE columns.id = ranked.id
				""")
				.param("b", boardId).update();
	}

	/** 追加・変更の応答用。cards は空で返す。 */
	Optional<ColumnView> findById(long id) {
		return jdbc.sql("SELECT id, name, position, is_done FROM columns WHERE id = :id")
				.param("id", id)
				.query((rs, n) -> new ColumnView(rs.getLong("id"), rs.getString("name"), rs.getInt("position"),
						rs.getBoolean("is_done"), List.of()))
				.optional();
	}

}
