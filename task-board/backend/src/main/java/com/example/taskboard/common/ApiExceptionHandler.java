package com.example.taskboard.common;

import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.TypeMismatchException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;
import org.springframework.web.servlet.resource.NoResourceFoundException;

/**
 * エラー応答を {"error": "理由"} の形にそろえる。
 * Spring MVC が投げる標準の例外（405・415 など）は、親クラスがステータスとヘッダーを決め、ここでは本文だけを差し替える。
 */
@RestControllerAdvice
public class ApiExceptionHandler extends ResponseEntityExceptionHandler {

	private static final Logger log = LoggerFactory.getLogger(ApiExceptionHandler.class);

	private static final String SERVER_ERROR = "サーバーでエラーが発生しました";

	@ExceptionHandler(NotFoundException.class)
	ResponseEntity<Map<String, String>> notFound(NotFoundException e) {
		return error(HttpStatus.NOT_FOUND, e.getMessage());
	}

	@ExceptionHandler(InvalidRequestException.class)
	ResponseEntity<Map<String, String>> invalidRequest(InvalidRequestException e) {
		return error(HttpStatus.BAD_REQUEST, e.getMessage());
	}

	@ExceptionHandler(ConflictException.class)
	ResponseEntity<Map<String, String>> conflict(ConflictException e) {
		return error(HttpStatus.CONFLICT, e.getMessage());
	}

	@ExceptionHandler(Exception.class)
	ResponseEntity<Map<String, String>> unexpected(Exception e) {
		log.error("予期しないエラー", e);
		return error(HttpStatus.INTERNAL_SERVER_ERROR, SERVER_ERROR);
	}

	/** 入力検証（Bean Validation）の違反。最初のメッセージを返す。 */
	@Override
	protected ResponseEntity<Object> handleMethodArgumentNotValid(MethodArgumentNotValidException e,
			HttpHeaders headers, HttpStatusCode status, WebRequest request) {
		String message = e.getBindingResult().getFieldErrors().stream()
				.map(f -> f.getDefaultMessage()).findFirst().orElse("入力が正しくありません");
		return body(e, message, headers, status, request);
	}

	/** JSON として読めない、日付の形式が違う、など。 */
	@Override
	protected ResponseEntity<Object> handleHttpMessageNotReadable(HttpMessageNotReadableException e,
			HttpHeaders headers, HttpStatusCode status, WebRequest request) {
		return body(e, "リクエストの形式が正しくありません（期限は YYYY-MM-DD の日付にしてください）", headers, status, request);
	}

	@Override
	protected ResponseEntity<Object> handleTypeMismatch(TypeMismatchException e,
			HttpHeaders headers, HttpStatusCode status, WebRequest request) {
		return body(e, "ID の形式が正しくありません", headers, status, request);
	}

	/** 存在しないパス（favicon.ico など）。 */
	@Override
	protected ResponseEntity<Object> handleNoResourceFoundException(NoResourceFoundException e,
			HttpHeaders headers, HttpStatusCode status, WebRequest request) {
		return body(e, "見つかりません", headers, status, request);
	}

	/** 上で扱っていない標準の例外は、すべてここを通る。 */
	@Override
	protected ResponseEntity<Object> handleExceptionInternal(Exception e, Object body, HttpHeaders headers,
			HttpStatusCode status, WebRequest request) {
		if (status.is5xxServerError()) {
			log.error("予期しないエラー", e);
		}
		Object errorBody = body instanceof Map ? body : Map.of("error", defaultMessage(status));
		return super.handleExceptionInternal(e, errorBody, headers, status, request);
	}

	private ResponseEntity<Object> body(Exception e, String message, HttpHeaders headers, HttpStatusCode status,
			WebRequest request) {
		return handleExceptionInternal(e, Map.of("error", message), headers, status, request);
	}

	private static String defaultMessage(HttpStatusCode status) {
		if (status.value() == HttpStatus.METHOD_NOT_ALLOWED.value()) {
			return "この操作（HTTPメソッド）は使えません";
		}
		if (status.value() == HttpStatus.UNSUPPORTED_MEDIA_TYPE.value()) {
			return "リクエストの形式（Content-Type）は application/json にしてください";
		}
		return status.is5xxServerError() ? SERVER_ERROR : "リクエストが正しくありません";
	}

	private static ResponseEntity<Map<String, String>> error(HttpStatus status, String message) {
		return ResponseEntity.status(status).body(Map.of("error", message));
	}

}
