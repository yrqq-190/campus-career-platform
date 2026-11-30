package com.campus.career.notes;

import com.campus.career.common.ApiResponse;
import com.campus.career.common.RequestIdFilter;
import com.campus.career.common.StudentIdentity;
import com.campus.career.notes.dto.InterviewNoteListResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * M7 面经外链 API 层，对应 docs/architecture.md §4.7。
 *
 * <p>本任务先实现 GET 列表端点（AC-1、AC-3）；收录与点击探测端点由后续任务接上。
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
            @Min(value = 1, message = "pageSize 最小为 1")
            @Max(value = 100, message = "pageSize 最大为 100") Integer pageSize,
            @RequestHeader(value = StudentIdentity.HEADER, required = false) String studentHeader,
            HttpServletRequest request) {

        InterviewNoteListResponse body = service.list(
                StudentIdentity.resolve(studentHeader), position, direction, source, page, pageSize);
        return ResponseEntity.ok(ApiResponse.ok(requestId(request), body));
    }

    private String requestId(HttpServletRequest request) {
        Object id = request.getAttribute(RequestIdFilter.ATTR);
        return id == null ? null : id.toString();
    }
}
