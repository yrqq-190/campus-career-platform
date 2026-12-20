package com.campus.career.notes;

import com.campus.career.common.ApiResponse;
import com.campus.career.common.BusinessException;
import com.campus.career.common.ErrorCode;
import com.campus.career.common.RequestIdFilter;
import com.campus.career.common.StudentIdentity;
import com.campus.career.notes.dto.InterviewNoteListResponse;
import com.campus.career.notes.dto.PublishInterviewNoteRequest;
import com.campus.career.notes.dto.PublishInterviewNoteResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.constraints.Min;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * M7 面经外链 API 层，对应 docs/architecture.md §4.7 与 spec/mvp2-scope.md 的 MVP2-M7-1~3。
 *
 * <p>GET 列表沿用 MVP1；POST 收录外链为 MVP2 新增（只收外链与元信息，不含正文）。
 */
@Validated
@RestController
@RequestMapping("/api/v1/interview-notes")
public class InterviewNoteController {

    private final InterviewNoteService service;

    public InterviewNoteController(InterviewNoteService service) {
        this.service = service;
    }

    @GetMapping
    public ResponseEntity<ApiResponse<InterviewNoteListResponse>> list(
            @RequestParam(required = false) String position,
            @RequestParam(required = false) String direction,
            @RequestParam(required = false) String source,
            @RequestParam(defaultValue = "1") @Min(value = 1, message = "page 最小为 1") Integer page,
            @RequestParam(defaultValue = "10")
            @Min(value = 1, message = "pageSize 最小为 1") Integer pageSize,
            @RequestHeader(value = StudentIdentity.HEADER, required = false) String studentHeader,
            HttpServletRequest request) {
        if (pageSize > 100) {
            // MVP2-M7-2 / spec §五：pageSize > 100 → 400 INVALID_ARGUMENT，不查询
            throw new BusinessException(ErrorCode.INVALID_ARGUMENT, "pageSize 最大为 100");
        }

        InterviewNoteListResponse body = service.list(
                StudentIdentity.resolve(studentHeader), position, direction, source, page, pageSize);
        return ResponseEntity.ok(ApiResponse.ok(requestId(request), body));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<PublishInterviewNoteResponse>> publish(
            @RequestBody(required = false) PublishInterviewNoteRequest payload,
            @RequestHeader(value = StudentIdentity.HEADER, required = false) String studentHeader,
            HttpServletRequest request) {
        PublishInterviewNoteResponse body = service.publish(
                StudentIdentity.resolve(studentHeader), payload);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok(requestId(request), body));
    }

    private String requestId(HttpServletRequest request) {
        Object id = request.getAttribute(RequestIdFilter.ATTR);
        return id == null ? null : id.toString();
    }
}
