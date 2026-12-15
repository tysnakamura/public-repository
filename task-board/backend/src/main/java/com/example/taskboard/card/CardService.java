package com.example.taskboard.card;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.taskboard.board.BoardDetail.CardView;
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

	void delete(long id) {
		Long columnId = repository.findColumnId(id)
				.orElseThrow(() -> new NotFoundException("カードが見つかりません: " + id));
		repository.delete(id);
		repository.renumber(columnId); // 同じ列の position を0からの連番に振り直す
	}

}
