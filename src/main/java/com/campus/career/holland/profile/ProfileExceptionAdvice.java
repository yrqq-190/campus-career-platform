package com.campus.career.holland.profile;

import com.campus.career.common.ApiResponse;
import com.campus.career.common.ErrorCode;
import com.campus.career.common.RequestIdFilter;
import com.campus.career.common.StudentIdentity;
import com.campus.career.common.StudentNotFoundException;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * 画像模块的失败响应处理，接 AC-8 的计分数据异常与「学号不存在」两种。
 *
 * <p>单独成类的原因与 {@code QuizExceptionAdvice} 一致：common 包不能反向依赖业务包。
 *
 * <p>与 {@code QuizExceptionAdvice} 同为最高优先级，两者处理的异常类型不重叠，
 * 不会互相抢；真正要防的是 common 里那个 {@code @ExceptionHandler(Exception.class)}
 * 兜底分支把 500 的响应体换成不可读的「服务内部错误」。
 */
@Order(Ordered.HIGHEST_PRECEDENCE)
@RestControllerAdvice
public class ProfileExceptionAdvice {

    /** 无专属业务码时的 {@code code} 取值：HTTP 状态名，不进 {@link ErrorCode} 白名单。 */
    private static final String CODE_NOT_FOUND = "NOT_FOUND";

    private static final Logger log = LoggerFactory.getLogger(ProfileExceptionAdvice.class);

    @ExceptionHandler(ScoreNotTraceableException.class)
    public ResponseEntity<ApiResponse<Void>> handleNotTraceable(ScoreNotTraceableException ex,
                                                                HttpServletRequest request) {
        // 只记类型与请求路径，不记六维分数与作答内容（NFR-2）
        log.error("计分无法追溯 uri={} reason={}", request.getRequestURI(), ex.getMessage());
        return ResponseEntity.status(ErrorCode.SCORE_NOT_TRACEABLE.httpStatus())
                .body(ApiResponse.error(ErrorCode.SCORE_NOT_TRACEABLE,
                        ErrorCode.SCORE_NOT_TRACEABLE.defaultMessage(), requestId(request)));
    }

    /**
     * 请求头学号在 {@code student} 表查不到：404 + {@code code = "NOT_FOUND"}。
     *
     * <p>{@code code} 直接回 HTTP 状态名，不往 {@link ErrorCode} 白名单里加码 ——
     * 与「不新增 spec 之外业务码」的约定一致（口径见 architecture 第 4 章通用约定、#161），
     * 写法与 M5 的 {@code MockInterviewException} 相同。
     */
    @ExceptionHandler(StudentNotFoundException.class)
    public ResponseEntity<ApiResponse<Void>> handleStudentNotFound(StudentNotFoundException ex,
                                                                  HttpServletRequest request) {
        // 只记请求路径与状态码，不记学号本身（学号属学生身份信息，NFR-2）
        log.warn("学号不存在 uri={} code={}", request.getRequestURI(), CODE_NOT_FOUND);
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(new ApiResponse<>(CODE_NOT_FOUND,
                        "学生标识不存在，请确认请求头 " + StudentIdentity.HEADER + " 与演示数据一致",
                        requestId(request), null));
    }

    private String requestId(HttpServletRequest request) {
        Object id = request.getAttribute(RequestIdFilter.ATTR);
        return id == null ? null : id.toString();
    }
}
