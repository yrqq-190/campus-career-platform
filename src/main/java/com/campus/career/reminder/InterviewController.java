package com.campus.career.reminder;

import com.campus.career.reminder.dto.InterviewResponse;
import com.campus.career.reminder.dto.ReminderListResponse;
import com.campus.career.reminder.dto.RescheduleResponse;
import com.campus.career.reminder.dto.RegisterInterviewRequest;
import com.campus.career.reminder.dto.UpdateInterviewRequest;
import com.campus.career.common.ApiResponse;
import com.campus.career.common.RequestIdFilter;
import com.campus.career.common.StudentIdentity;
import jakarta.servlet.http.HttpServletRequest;
import java.util.Arrays;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * M6 面试登记与提醒 API 层（architecture 4.6），对应 MVP2-M6-1/2/3。
 *
 * <p>Controller 只做路由与参数绑定，业务判定在 {@link InterviewService}；
 * 学生身份由 {@link StudentIdentity} 统一解析，缺省回落 demo-student。
 */
@RestController
@RequestMapping("/api/v1/interviews")
public class InterviewController {

    private static final String CANCELLED = InterviewStatus.CANCELLED.name();

    private final InterviewService interviewService;
    private final ReminderRepository reminderRepository;

    public InterviewController(InterviewService interviewService,
                               ReminderRepository reminderRepository) {
        this.interviewService = interviewService;
        this.reminderRepository = reminderRepository;
    }

    /** 登记面试并生成 5 条提醒（201，MVP2-M6-1）。 */
    @PostMapping
    public ResponseEntity<ApiResponse<InterviewResponse>> register(
            @RequestBody RegisterInterviewRequest payload,
            @RequestHeader(value = StudentIdentity.HEADER, required = false) String studentHeader,
            HttpServletRequest request) {
        String studentId = StudentIdentity.resolve(studentHeader);
        InterviewService.RegistrationResult result = interviewService.register(
                studentId, payload.company(), payload.position(), payload.startTime(),
                payload.departureTime(), payload.location(), payload.format());
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok(requestId(request),
                        InterviewResponse.of(result.interview(), result.reminders())));
    }

    /** 改期或取消（200）；按请求体字段分流。 */
    @PatchMapping("/{interviewId}")
    public ResponseEntity<ApiResponse<RescheduleResponse>> update(
            @PathVariable String interviewId,
            @RequestBody UpdateInterviewRequest payload,
            @RequestHeader(value = StudentIdentity.HEADER, required = false) String studentHeader,
            HttpServletRequest request) {
        String studentId = StudentIdentity.resolve(studentHeader);

        if (payload.status() != null && CANCELLED.equals(payload.status().trim())) {
            Interview cancelled = interviewService.cancel(studentId, interviewId);
            RescheduleResponse body = RescheduleResponse.of(
                    cancelled, List.of(), Arrays.asList(ReminderNodeType.values()));
            return ResponseEntity.ok(ApiResponse.ok(requestId(request), body));
        }

        InterviewService.RescheduleResult result = interviewService.reschedule(
                studentId, interviewId, payload.startTime(), payload.departureTime());
        return ResponseEntity.ok(ApiResponse.ok(requestId(request),
                RescheduleResponse.of(result.interview(),
                        result.activeReminders(), result.skippedExpiredNodes())));
    }

    /** 查询某面试的提醒任务状态（200，architecture 4.6.3）。 */
    @GetMapping("/{interviewId}/reminders")
    public ResponseEntity<ApiResponse<ReminderListResponse>> reminders(
            @PathVariable String interviewId,
            @RequestHeader(value = StudentIdentity.HEADER, required = false) String studentHeader,
            HttpServletRequest request) {
        String studentId = StudentIdentity.resolve(studentHeader);
        // 归属校验：不存在或非本人统一 404，不暴露存在性
        interviewService.requireOwnedInterview(studentId, interviewId);
        List<Reminder> reminders = reminderRepository.findByInterview(interviewId);
        return ResponseEntity.ok(ApiResponse.ok(requestId(request),
                ReminderListResponse.of(interviewId, reminders)));
    }

    private String requestId(HttpServletRequest request) {
        Object id = request.getAttribute(RequestIdFilter.ATTR);
        return id == null ? null : id.toString();
    }
}