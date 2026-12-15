package com.example.taskboard.board;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.taskboard.common.NotFoundException;

@Service
@Transactional(readOnly = true)
class BoardService {

	private final BoardRepository repository;

	BoardService(BoardRepository repository) {
		this.repository = repository;
	}

	List<BoardSummary> listBoards() {
		return repository.findAll();
	}

	BoardDetail getBoard(long id) {
		return repository.findDetail(id)
				.orElseThrow(() -> new NotFoundException("ボードが見つかりません: " + id));
	}

}
