package com.campus.career.application.dto;

import com.campus.career.application.JobApplication;
import com.fasterxml.jackson.annotation.JsonPropertyOrder;
import java.time.OffsetDateTime;

/**
 * 投递记录响应体（成功路径与后续状态流转共用）。
 *
 * <p>字段对齐 architecture 4.4.1 与 spec §4.1：{@code status} 返回英文编码
 * {@code APPLIED / VIEWED / INTERVIEWING / CLOSED}，中文只由前端按映射展示。
 */
@JsonPropertyOrder({"applicationId", "jobId", "title", "status", "createdAt", "updatedAt"})
public record ApplicationResponse(
        String applicationId,
        String jobId,
        String title,
        String status,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt) {

    public static ApplicationResponse of(JobApplication application) {
        return new ApplicationResponse(
                application.applicationId(),
                application.jobId(),
                application.jobTitle(),
                application.status(),
                application.createdAt(),
                application.updatedAt());
    }
}
