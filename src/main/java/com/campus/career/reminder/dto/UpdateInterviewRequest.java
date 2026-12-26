package com.campus.career.reminder.dto;

import java.time.OffsetDateTime;

/**
 * 面试改期 / 取消请求体（architecture 4.6.2）。
 *
 * <p>改期：传 startTime（可附 departureTime），status 留空；
 * 取消：传 status = CANCELLED。两类动作在控制器按字段分流。
 */
public record UpdateInterviewRequest(
        OffsetDateTime startTime,
        OffsetDateTime departureTime,
        String status) {
}