package com.example.taskboard.board;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.taskboard.common.ConflictException;
import com.example.taskboard.common.NotFoundException;

@Service
@Transactional(readOnly = true)
class BoardService {

	static final String DEFAULT_BOARD_NAME = "マイボード";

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

	/** ボードと既定の3列（To Do / Doing / Done=完了列）を、1つのトランザクションで作る。 */
	@Transactional
	BoardDetail createBoard(String name) {
		long id = repository.insert(name);
		repository.insertColumn(id, "To Do", 0, false);
		repository.insertColumn(id, "Doing", 1, false);
		repository.insertColumn(id, "Done", 2, true);
		return getBoard(id);
	}

	@Transactional
	BoardSummary renameBoard(long id, String name) {
		if (!repository.rename(id, name)) {
			throw new NotFoundException("ボードが見つかりません: " + id);
		}
		return new BoardSummary(id, name);
	}

	/** 列・カードも一緒に消える（外部キーの ON DELETE CASCADE）。最後の1つは削除できない。 */
	@Transactional
	void deleteBoard(long id) {
		getBoard(id); // 存在確認（404）
		if (repository.count() <= 1) {
			throw new ConflictException("最後のボードは削除できません");
		}
		repository.delete(id);
	}

	/** ボードが1つもなければ、既定のボードを作る（F-10）。 */
	@Transactional
	void ensureDefaultBoard() {
		if (repository.count() == 0) {
			createBoard(DEFAULT_BOARD_NAME);
		}
	}

}
