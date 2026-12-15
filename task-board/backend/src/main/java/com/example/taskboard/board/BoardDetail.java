package com.example.taskboard.board;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;

/** ボードと、その列・カード。GET /api/boards/{id} の応答。 */
public record BoardDetail(long id, String name, List<ColumnView> columns) {

	public record ColumnView(long id, String name, int position, boolean isDone, List<CardView> cards) {
	}

	public record CardView(long id, String title, String description, String priority, LocalDate dueDate,
			int position, OffsetDateTime createdAt, OffsetDateTime updatedAt) {
	}

}
