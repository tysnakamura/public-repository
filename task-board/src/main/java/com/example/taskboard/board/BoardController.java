package com.example.taskboard.board;

import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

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

	@GetMapping("/{id}")
	BoardDetail get(@PathVariable long id) {
		return service.getBoard(id);
	}

}
