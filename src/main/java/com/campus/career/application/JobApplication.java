package com.campus.career.application;

import java.time.OffsetDateTime;

/**
 * M4 投递记录领域模型。
 *
 * <p>{@code jobId} 保持对外字符串（如 {@code J001}，内存 profile 直接用 {@code JobCatalog} 解析）；
 * {@code status} 存英文编码（{@link ApplicationStatus}），中文只进 message 与前端展示。
 * {@code version} 为乐观锁版本号，与 {@code application.version} 列口径一致。
 */
public record JobApplication(
        String applicationId,
        String studentId,
        String jobId,
        String jobTitle,
        String status,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt,
        int version) {
}
