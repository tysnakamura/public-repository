package com.example.taskboard.column;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * 列の追加・変更のリクエスト。名前は前後の空白を除いて1〜20文字。
 * isDone を省略すると、追加では false、変更では現在の値のまま。
 */
public record ColumnRequest(
		@NotBlank(message = "列名を入力してください") @Size(max = 20, message = "列名は20文字以内で入力してください") String name,
		Boolean isDone) {

	public ColumnRequest {
		name = name == null ? null : name.strip();
	}

}
