package com.campus.career.application;

import com.campus.career.application.dto.ApplicationResponse;
import com.campus.career.application.dto.CreateApplicationRequest;
import com.campus.career.application.dto.UpdateApplicationStatusRequest;
import com.campus.career.common.ApiResponse;
import com.campus.career.common.RequestIdFilter;
import com.campus.career.common.StudentIdentity;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * M4 投递状态登记 API 层，对应 spec/mvp2-scope.md §4.1 与 MVP2-M4-1~4。
 *
 * <p>Controller 只做路由与参数绑定，业务判定全部在 {@link ApplicationService}；
 * 学生身份由 {@link StudentIdentity} 统一解析，缺省回落 {@code demo-student}。
 */
@RestController
@RequestMapping("/api/v1/applications")
public class ApplicationController {

    private final ApplicationService service;

    public ApplicationController(ApplicationService service) {
        this.service = service;
    }

    @PostMapping
    public ResponseEntity<ApiResponse<ApplicationResponse>> create(
            @RequestBody(required = false) CreateApplicationRequest payload,
            @RequestHeader(value = StudentIdentity.HEADER, required = false) String studentHeader,
            HttpServletRequest request) {
        String jobId = payload == null ? null : payload.jobId();
        String status = payload == null ? null : payload.status();
        JobApplication application = service.create(
                StudentIdentity.resolve(studentHeader), jobId, status);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok(requestId(request), ApplicationResponse.of(application)));
    }

    @PatchMapping("/{applicationId}")
    public ResponseEntity<ApiResponse<ApplicationResponse>> updateStatus(
            @PathVariable String applicationId,
            @RequestBody(required = false) UpdateApplicationStatusRequest payload,
            @RequestHeader(value = StudentIdentity.HEADER, required = false) String studentHeader,
            HttpServletRequest request) {
        String targetStatus = payload == null ? null : payload.status();
        JobApplication application = service.updateStatus(
                StudentIdentity.resolve(studentHeader), applicationId, targetStatus);
        return ResponseEntity.ok()
                .body(ApiResponse.ok(requestId(request), ApplicationResponse.of(application)));
    }

    private String requestId(HttpServletRequest request) {
        Object id = request.getAttribute(RequestIdFilter.ATTR);
        return id == null ? null : id.toString();
    }
}
