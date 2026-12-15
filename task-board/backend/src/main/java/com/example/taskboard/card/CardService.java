package com.example.taskboard.card;

import java.util.ArrayList;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.taskboard.board.BoardDetail.CardView;
import com.example.taskboard.common.ConflictException;
import com.example.taskboard.common.NotFoundException;

@Service
@Transactional
class CardService {

	private final CardRepository repository;

	CardService(CardRepository repository) {
		this.repository = repository;
	}

	CardView create(long columnId, CardRequest r) {
		if (!repository.columnExists(columnId)) {
			throw new NotFoundException("列が見つかりません: " + columnId);
		}
		long id = repository.insert(columnId, r.title(), r.description() == null ? "" : r.description(),
				r.priority() == null ? "medium" : r.priority(), r.dueDate());
		return repository.findById(id).orElseThrow();
	}

	CardView update(long id, CardRequest r) {
		CardView current = repository.findById(id)
				.orElseThrow(() -> new NotFoundException("カードが見つかりません: " + id));
		repository.update(id, r.title(), r.description() == null ? "" : r.description(),
				r.priority() == null ? current.priority() : r.priority(), r.dueDate());
		return repository.findById(id).orElseThrow();
	}

	/**
	 * カードを toColumnId の index 番目へ移す。移動先の position を連番に振り直し、
	 * 別の列から来たときは移動元も振り直す。1つのトランザクションで行う。
	 */
	CardView move(long id, long toColumnId, Integer index) {
		long fromColumnId = repository.findColumnId(id)
				.orElseThrow(() -> new NotFoundException("カードが見つかりません: " + id));
		Long toBoard = repository.findBoardIdOfColumn(toColumnId)
				.orElseThrow(() -> new NotFoundException("列が見つかりません: " + toColumnId));
		if (!toBoard.equals(repository.findBoardIdOfColumn(fromColumnId).orElseThrow())) {
			throw new ConflictException("別のボードの列には移動できません");
		}

		List<Long> order = new ArrayList<>(repository.findIdsInColumn(toColumnId));
		order.remove(Long.valueOf(id));
		int at = index == null ? order.size() : Math.min(index, order.size());
		order.add(at, id);

		repository.setColumn(id, toColumnId);
		for (int i = 0; i < order.size(); i++) {
			repository.setPosition(order.get(i), i);
		}
		if (fromColumnId != toColumnId) {
			repository.renumber(fromColumnId);
		}
		return repository.findById(id).orElseThrow();
	}

	void delete(long id) {
		Long columnId = repository.findColumnId(id)
				.orElseThrow(() -> new NotFoundException("カードが見つかりません: " + id));
		repository.delete(id);
		repository.renumber(columnId); // 同じ列の position を0からの連番に振り直す
	}

}
