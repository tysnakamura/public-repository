package com.example.taskboard.column;

import java.util.HashSet;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.taskboard.board.BoardDetail.ColumnView;
import com.example.taskboard.common.ConflictException;
import com.example.taskboard.common.InvalidRequestException;
import com.example.taskboard.common.NotFoundException;

@Service
@Transactional
class ColumnService {

	static final int MAX_COLUMNS = 8;

	private final ColumnRepository repository;

	ColumnService(ColumnRepository repository) {
		this.repository = repository;
	}

	/** ボードの右端に追加する。1ボード最大8列。 */
	ColumnView create(long boardId, ColumnRequest r) {
		if (!repository.boardExists(boardId)) {
			throw new NotFoundException("ボードが見つかりません: " + boardId);
		}
		if (repository.countByBoard(boardId) >= MAX_COLUMNS) {
			throw new ConflictException("列は最大" + MAX_COLUMNS + "列までです");
		}
		long id = repository.insert(boardId, r.name(), Boolean.TRUE.equals(r.isDone()));
		return repository.findById(id).orElseThrow();
	}

	/** columnIds は、ボードの全列を1回ずつ含んでいなければならない。position を並び順の連番にする。 */
	List<ColumnView> reorder(long boardId, List<Long> columnIds) {
		if (!repository.boardExists(boardId)) {
			throw new NotFoundException("ボードが見つかりません: " + boardId);
		}
		List<Long> current = repository.findIdsByBoard(boardId);
		if (columnIds.size() != current.size() || new HashSet<>(columnIds).size() != columnIds.size()
				|| !new HashSet<>(current).equals(new HashSet<>(columnIds))) {
			throw new InvalidRequestException("列の並びが正しくありません。このボードの全ての列を、1回ずつ指定してください");
		}
		for (int i = 0; i < columnIds.size(); i++) {
			repository.setPosition(columnIds.get(i), i);
		}
		return columnIds.stream().map(id -> repository.findById(id).orElseThrow()).toList();
	}

	ColumnView update(long id, ColumnRequest r) {
		ColumnView current = repository.findById(id)
				.orElseThrow(() -> new NotFoundException("列が見つかりません: " + id));
		repository.update(id, r.name(), r.isDone() == null ? current.isDone() : r.isDone());
		return repository.findById(id).orElseThrow();
	}

	/** カードがある列、最後の1列は削除できない。削除後、残りの列の position を連番に振り直す。 */
	void delete(long id) {
		long boardId = repository.findBoardId(id)
				.orElseThrow(() -> new NotFoundException("列が見つかりません: " + id));
		if (repository.countCards(id) > 0) {
			throw new ConflictException("カードがある列は削除できません。先にカードを移動または削除してください");
		}
		if (repository.countByBoard(boardId) <= 1) {
			throw new ConflictException("最後の1列は削除できません");
		}
		repository.delete(id);
		repository.renumber(boardId);
	}

}
