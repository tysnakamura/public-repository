package com.example.taskboard.common;

/** 現在の状態では操作できないことを表す。API では 409 になる。 */
public class ConflictException extends RuntimeException {

	public ConflictException(String message) {
		super(message);
	}

}
