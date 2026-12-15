package com.example.taskboard.common;

/** Service で見つかった、入力の誤り（Bean Validation では判定できないもの）。API では 400 になる。 */
public class InvalidRequestException extends RuntimeException {

	public InvalidRequestException(String message) {
		super(message);
	}

}
