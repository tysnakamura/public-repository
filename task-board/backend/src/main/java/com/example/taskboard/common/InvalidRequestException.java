package com.example.taskboard.common;

/** Service で見つかった、入力の誤り（Bean Validation では判定できないもの）。API では 400 になる。 */
public class InvalidRequestException extends RuntimeException {

	private static final long serialVersionUID = 1L;

	public InvalidRequestException(String message) {
		super(message);
	}

}
