package com.example.taskboard.column;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.example.taskboard.board.BoardDetail.ColumnView;

import jakarta.validation.Valid;

@RestController
class ColumnController {

	private final ColumnService service;

	ColumnController(ColumnService service) {
		this.service = service;
	}

	@PostMapping("/api/boards/{boardId}/columns")
	@ResponseStatus(HttpStatus.CREATED)
	ColumnView create(@PathVariable long boardId, @Valid @RequestBody ColumnRequest request) {
		return service.create(boardId, request);
	}

	/** 列の並び替え。ボードの全列のIDを、新しい順に渡す。 */
	@PutMapping("/api/boards/{boardId}/columns/order")
	List<ColumnView> reorder(@PathVariable long boardId, @Valid @RequestBody ColumnOrderRequest request) {
		return service.reorder(boardId, request.columnIds());
	}

	@PatchMapping("/api/columns/{id}")
	ColumnView update(@PathVariable long id, @Valid @RequestBody ColumnRequest request) {
		return service.update(id, request);
	}

	@DeleteMapping("/api/columns/{id}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void delete(@PathVariable long id) {
		service.delete(id);
	}

}
