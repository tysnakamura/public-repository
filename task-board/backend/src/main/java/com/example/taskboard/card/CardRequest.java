package com.example.taskboard.card;

import java.time.LocalDate;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * カードの追加・変更のリクエスト。
 * タイトルは前後の空白を除いてから検証する。description と dueDate は省略可。
 * priority を省略すると、追加では medium、変更では現在の値のまま。
 */
public record CardRequest(
		@NotBlank(message = "タイトルを入力してください") @Size(max = 50, message = "タイトルは50文字以内で入力してください") String title,
		@Size(max = 500, message = "説明文は500文字以内で入力してください") String description,
		@Pattern(regexp = "high|medium|low", message = "優先度は high / medium / low のいずれかにしてください") String priority,
		LocalDate dueDate) {

	public CardRequest {
		title = title == null ? null : title.strip();
	}

}
