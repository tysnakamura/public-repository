package com.example.taskboard.board;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/boards")
class BoardController {

	private final BoardService service;

	BoardController(BoardService service) {
		this.service = service;
	}

	@GetMapping
	List<BoardSummary> list() {
		return service.listBoards();
	}

	/** q があれば、タイトルか説明文に q を含むカードだけを返す（検索）。列は全て返す。 */
	@GetMapping("/{id}")
	BoardDetail get(@PathVariable long id, @RequestParam(required = false) String q) {
		return service.getBoard(id, q);
	}

	@PostMapping
	@ResponseStatus(HttpStatus.CREATED)
	BoardDetail create(@Valid @RequestBody BoardRequest request) {
		return service.createBoard(request.name());
	}

	@PatchMapping("/{id}")
	BoardSummary rename(@PathVariable long id, @Valid @RequestBody BoardRequest request) {
		return service.renameBoard(id, request.name());
	}

	@DeleteMapping("/{id}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void delete(@PathVariable long id) {
		service.deleteBoard(id);
	}

}
