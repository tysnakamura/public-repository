package com.example.taskboard.card;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import com.example.taskboard.board.BoardDetail.CardView;

@Repository
class CardRepository {

	private final JdbcClient jdbc;

	CardRepository(JdbcClient jdbc) {
		this.jdbc = jdbc;
	}

	boolean columnExists(long columnId) {
		return jdbc.sql("SELECT EXISTS (SELECT 1 FROM columns WHERE id = :id)")
				.param("id", columnId).query(Boolean.class).single();
	}

	/** 列の末尾に追加する。 */
	long insert(long columnId, String title, String description, String priority, LocalDate dueDate) {
		return jdbc.sql("""
				INSERT INTO cards (column_id, title, description, priority, due_date, position)
				VALUES (:columnId, :title, :description, :priority, :dueDate,
				        (SELECT COALESCE(MAX(position) + 1, 0) FROM cards WHERE column_id = :columnId))
				RETURNING id
				""")
				.param("columnId", columnId)
				.param("title", title)
				.param("description", description)
				.param("priority", priority)
				.param("dueDate", dueDate)
				.query(Long.class).single();
	}

	void update(long id, String title, String description, String priority, LocalDate dueDate) {
		jdbc.sql("""
				UPDATE cards
				SET title = :title, description = :description, priority = :priority,
				    due_date = :dueDate, updated_at = now()
				WHERE id = :id
				""")
				.param("id", id)
				.param("title", title)
				.param("description", description)
				.param("priority", priority)
				.param("dueDate", dueDate)
				.update();
	}

	Optional<Long> findColumnId(long id) {
		return jdbc.sql("SELECT column_id FROM cards WHERE id = :id").param("id", id).query(Long.class).optional();
	}

	Optional<Long> findBoardIdOfColumn(long columnId) {
		return jdbc.sql("SELECT board_id FROM columns WHERE id = :id").param("id", columnId).query(Long.class).optional();
	}

	/** 列内のカードIDを、現在の表示順（position, id）で返す。 */
	List<Long> findIdsInColumn(long columnId) {
		return jdbc.sql("SELECT id FROM cards WHERE column_id = :c ORDER BY position, id")
				.param("c", columnId).query(Long.class).list();
	}

	void setColumn(long id, long columnId) {
		jdbc.sql("UPDATE cards SET column_id = :c, updated_at = now() WHERE id = :id")
				.param("c", columnId).param("id", id).update();
	}

	void setPosition(long id, int position) {
		jdbc.sql("UPDATE cards SET position = :p WHERE id = :id").param("p", position).param("id", id).update();
	}

	void delete(long id) {
		jdbc.sql("DELETE FROM cards WHERE id = :id").param("id", id).update();
	}

	/** 列内の position を、現在の順序のまま0からの連番に振り直す。 */
	void renumber(long columnId) {
		jdbc.sql("""
				UPDATE cards SET position = ranked.rn - 1
				FROM (SELECT id, ROW_NUMBER() OVER (ORDER BY position, id) AS rn
				      FROM cards WHERE column_id = :columnId) ranked
				WHERE cards.id = ranked.id
				""")
				.param("columnId", columnId)
				.update();
	}

	Optional<CardView> findById(long id) {
		return jdbc.sql("""
				SELECT id, title, description, priority, due_date, position, created_at, updated_at
				FROM cards WHERE id = :id
				""")
				.param("id", id)
				.query((rs, n) -> new CardView(
						rs.getLong("id"),
						rs.getString("title"),
						rs.getString("description"),
						rs.getString("priority"),
						rs.getObject("due_date", LocalDate.class),
						rs.getInt("position"),
						rs.getObject("created_at", OffsetDateTime.class),
						rs.getObject("updated_at", OffsetDateTime.class)))
				.optional();
	}

}
