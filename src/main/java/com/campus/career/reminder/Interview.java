package com.campus.career.reminder;

import java.time.OffsetDateTime;

/**
 * M6 面试登记领域模型，字段对齐 db/schema.sql 的 interview 表与 architecture 4.6.1。
 *
 * <p>{@code departureTime} 保留用户原值，可为 null；为 null 时 {@code baselineFallback = true}，
 * 前 2 小时提醒按开始时间倒推（AC-8）。{@code status} 存英文编码（{@link InterviewStatus}）。
 */
public record Interview(
        String interviewId,
        String studentId,
        String company,
        String position,
        String location,
        String format,
        OffsetDateTime startTime,
        OffsetDateTime departureTime,
        InterviewStatus status,
        boolean baselineFallback,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt) {
}