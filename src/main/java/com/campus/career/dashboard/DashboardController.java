package com.campus.career.dashboard;

import com.campus.career.common.ApiResponse;
import com.campus.career.common.RequestIdFilter;
import com.campus.career.common.StudentIdentity;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * M8 求职档案看板 API 层（docs/architecture.md §4.8）。
 *
 * <p>本模块只读，不提供任何写端点：写方法由 Spring 返回 405（见 DashboardExceptionAdvice）。
 */
@RestController
@RequestMapping("/api/v1/dashboard")
public class DashboardController {

    private final DashboardService service;

    public DashboardController(DashboardService service) {
        this.service = service;
    }

    @GetMapping
    public ResponseEntity<ApiResponse<DashboardView>> dashboard(
            @RequestParam(value = "studentId", required = false) String requestedStudentId,
            @RequestParam(value = "section", required = false) String section,
            @RequestHeader(value = StudentIdentity.HEADER, required = false) String studentHeader,
            HttpServletRequest request) {
        String current = StudentIdentity.resolve(studentHeader);
        DashboardView view = service.dashboard(current, requestedStudentId, section);
        return ResponseEntity.ok(ApiResponse.ok(requestId(request), view));
    }

    @GetMapping("/sections/{section}")
    public ResponseEntity<ApiResponse<DashboardSectionView>> section(
            @PathVariable String section,
            @RequestParam(value = "studentId", required = false) String requestedStudentId,
            @RequestHeader(value = StudentIdentity.HEADER, required = false) String studentHeader,
            HttpServletRequest request) {
        String current = StudentIdentity.resolve(studentHeader);
        DashboardSectionView view = service.section(current, requestedStudentId, section);
        return ResponseEntity.ok(ApiResponse.ok(requestId(request), view));
    }

    private String requestId(HttpServletRequest request) {
        Object id = request.getAttribute(RequestIdFilter.ATTR);
        return id == null ? null : id.toString();
    }
}
