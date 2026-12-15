package com.example.taskboard.board;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

/** 起動時に、ボードが1つもなければ既定のボードを作る。 */
@Component
class DefaultBoardInitializer implements ApplicationRunner {

	private final BoardService service;

	DefaultBoardInitializer(BoardService service) {
		this.service = service;
	}

	@Override
	public void run(ApplicationArguments args) {
		service.ensureDefaultBoard();
	}

}
