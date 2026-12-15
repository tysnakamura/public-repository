package com.example.taskboard.card;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.example.taskboard.board.BoardDetail.CardView;

import jakarta.validation.Valid;

@RestController
class CardController {

	private final CardService service;

	CardController(CardService service) {
		this.service = service;
	}

	@PostMapping("/api/columns/{columnId}/cards")
	@ResponseStatus(HttpStatus.CREATED)
	CardView create(@PathVariable long columnId, @Valid @RequestBody CardRequest request) {
		return service.create(columnId, request);
	}

	@PatchMapping("/api/cards/{id}")
	CardView update(@PathVariable long id, @Valid @RequestBody CardRequest request) {
		return service.update(id, request);
	}

	/** 列間の移動と、同じ列内の並び替え（どちらも「移動先の列と位置」を指定する同じ操作）。 */
	@PostMapping("/api/cards/{id}/move")
	CardView move(@PathVariable long id, @Valid @RequestBody MoveRequest request) {
		return service.move(id, request.columnId(), request.index());
	}

	@DeleteMapping("/api/cards/{id}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void delete(@PathVariable long id) {
		service.delete(id);
	}

}
