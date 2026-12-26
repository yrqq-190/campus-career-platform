package com.campus.career.dashboard;

import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * 看板只读约束：写方法一律 405 Method Not Allowed（spec/module-08 NFR-3）。
 *
 * <p>common 的 {@code GlobalExceptionHandler} 有兜底 {@code @ExceptionHandler(Exception.class)}，
 * 若不在此处优先接住 {@link HttpRequestMethodNotSupportedException}，405 会被兜底成 500。
 * 方法不匹配时 HandlerMethod 尚未选定，{@code assignableTypes} 无法生效，故此处按 Spring
 * 默认语义全局恢复 405；按契约不新增业务码，仅返回 405 状态码。
 */
@Order(Ordered.HIGHEST_PRECEDENCE)
@RestControllerAdvice
public class DashboardExceptionAdvice {

    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<Void> handleMethodNotSupported(HttpRequestMethodNotSupportedException ex) {
        return ResponseEntity.status(HttpStatus.METHOD_NOT_ALLOWED).build();
    }
}
