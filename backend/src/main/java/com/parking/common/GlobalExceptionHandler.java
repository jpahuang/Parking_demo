package com.parking.common;

import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * Global exception handler — convert 500 to friendly 400 messages.
 */
@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(DuplicateKeyException.class)
    public Result<Void> handleDuplicate(DuplicateKeyException e) {
        log.warn("Duplicate key: {}", e.getMessage());
        return Result.fail(400, "数据重复,该编号/名称已存在");
    }

    @ExceptionHandler(org.springframework.http.converter.HttpMessageNotReadableException.class)
    public Result<Void> handleBadJson(org.springframework.http.converter.HttpMessageNotReadableException e) {
        log.warn("Bad JSON request: {}", e.getMessage());
        return Result.fail(400, "请求数据格式错误: " + (e.getMostSpecificCause() != null ? e.getMostSpecificCause().getMessage() : "未知"));
    }

    @ExceptionHandler(org.springframework.web.bind.MethodArgumentNotValidException.class)
    public Result<Void> handleValidation(org.springframework.web.bind.MethodArgumentNotValidException e) {
        log.warn("Validation error: {}", e.getMessage());
        return Result.fail(400, "参数校验失败: " + e.getBindingResult().getFieldError().getDefaultMessage());
    }

    @ExceptionHandler(Exception.class)
    public Result<Void> handleAny(Exception e) {
        log.error("Unhandled exception", e);
        String msg = e.getMessage() != null ? e.getMessage() : e.getClass().getSimpleName();
        // 截断太长的 SQL 错误
        if (msg.length() > 200) msg = msg.substring(0, 200) + "...";
        return Result.fail(500, msg);
    }
}
