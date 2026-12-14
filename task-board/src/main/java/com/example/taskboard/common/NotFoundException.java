package com.example.taskboard.common;

/** 対象が存在しないことを表す。API では 404 になる。 */
public class NotFoundException extends RuntimeException {

	public NotFoundException(String message) {
		super(message);
	}

}
