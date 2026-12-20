package com.campus.career.application;

import com.campus.career.common.ApiResponse;
import com.campus.career.common.ErrorCode;
import com.campus.career.common.RequestIdFilter;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * M4 专属异常处理：请求体不是合法 JSON（或类型不匹配）时归为 400 INVALID_ARGUMENT，
 * 避免落入 common 兜底 500；只作用于 {@link ApplicationController}。
 *
 * <p>业务异常（{@code BusinessException}）仍由 common 的 GlobalExceptionHandler 统一输出；
 * 本类声明 HIGHEST_PRECEDENCE 只保证 JSON 解析异常先被这里接住。
 */
@Order(Ordered.HIGHEST_PRECEDENCE)
@RestControllerAdvice(assignableTypes = ApplicationController.class)
public class ApplicationExceptionAdvice {

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ApiResponse<Void>> handleUnreadable(HttpMessageNotReadableException ex,
                                                              HttpServletRequest request) {
        return ResponseEntity.badRequest()
                .body(ApiResponse.error(ErrorCode.INVALID_ARGUMENT, "请求体不合法",
                        requestId(request)));
    }

    private String requestId(HttpServletRequest request) {
        Object id = request.getAttribute(RequestIdFilter.ATTR);
        return id == null ? null : id.toString();
    }
}
