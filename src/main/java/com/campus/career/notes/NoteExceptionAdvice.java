package com.campus.career.notes;

import com.campus.career.common.ApiResponse;
import com.campus.career.common.ErrorCode;
import com.campus.career.common.RequestIdFilter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolationException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;

/**
 * M7 参数校验 advice：类级 @Validated 的分页约束违反转 400，
 * 避免落入 common 兜底 500（骨架 T11 §2.3 的 400 口径）。
 */
@Order(Ordered.HIGHEST_PRECEDENCE)
@RestControllerAdvice
public class NoteExceptionAdvice {

    private static final String VALIDATION_ERROR = "VALIDATION_ERROR";

    private static final Logger log = LoggerFactory.getLogger(NoteExceptionAdvice.class);

    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<ApiResponse<Void>> handleConstraint(ConstraintViolationException ex,
                                                              HttpServletRequest request) {
        log.warn("面经列表参数校验失败 uri={}", request.getRequestURI());
        return ResponseEntity.badRequest()
                .body(new ApiResponse<>(VALIDATION_ERROR, "请求参数不合法",
                        requestId(request), null));
    }

    @ExceptionHandler(HandlerMethodValidationException.class)
    public ResponseEntity<ApiResponse<Void>> handleHandlerMethod(HandlerMethodValidationException ex,
                                                                 HttpServletRequest request) {
        log.warn("面经列表方法参数校验失败 uri={}", request.getRequestURI());
        return ResponseEntity.badRequest()
                .body(new ApiResponse<>(VALIDATION_ERROR, "请求参数不合法",
                        requestId(request), null));
    }

    /**
     * 请求体不是合法 JSON 或字段类型不匹配：按 spec 通用参数码 400 INVALID_ARGUMENT 返回，
     * 不落入 common 的 500 兜底。
     */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ApiResponse<Void>> handleUnreadable(HttpMessageNotReadableException ex,
                                                              HttpServletRequest request) {
        log.warn("面经请求体解析失败 uri={}", request.getRequestURI());
        return ResponseEntity.badRequest()
                .body(new ApiResponse<>(ErrorCode.INVALID_ARGUMENT.name(), "请求体不合法",
                        requestId(request), null));
    }

    private String requestId(HttpServletRequest request) {
        Object id = request.getAttribute(RequestIdFilter.ATTR);
        return id == null ? null : id.toString();
    }
}
