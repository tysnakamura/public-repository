package com.example.taskboard.board;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** ボードの作成・名前変更のリクエスト。名前は前後の空白を除いて1〜30文字。 */
public record BoardRequest(
		@NotBlank(message = "ボード名を入力してください") @Size(max = 30, message = "ボード名は30文字以内で入力してください") String name) {

	public BoardRequest {
		name = name == null ? null : name.strip();
	}

}
