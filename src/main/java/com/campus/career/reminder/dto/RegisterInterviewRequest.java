package com.campus.career.reminder.dto;

import java.time.OffsetDateTime;

/**
 * 面试登记请求体（architecture 4.6.1）。
 *
 * <p>{@code departureTime} 可缺省；缺省时前 2 小时提醒按 startTime 倒推，
 * 响应标记 baselineFallback = true（AC-8）。
 */
public record RegisterInterviewRequest(
        String company,
        String position,
        OffsetDateTime startTime,
        OffsetDateTime departureTime,
        String location,
        String format) {
}