package com.campus.career.reminder.dto;

import com.campus.career.reminder.Reminder;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonPropertyOrder;
import java.time.OffsetDateTime;

/**
 * 提醒任务状态视图（architecture 4.6.3）。
 *
 * <p>{@code lastError} 仅失败时有值；PENDING/SENT 不输出该字段。
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
@JsonPropertyOrder({"reminderId", "nodeType", "triggerAt", "sendStatus",
        "retryCount", "lastError"})
public record ReminderStatusView(
        String reminderId,
        String nodeType,
        OffsetDateTime triggerAt,
        String sendStatus,
        int retryCount,
        String lastError) {

    public static ReminderStatusView of(Reminder reminder) {
        return new ReminderStatusView(
                reminder.reminderId(),
                reminder.nodeType().name(),
                reminder.remindAt(),
                reminder.status().name(),
                reminder.retryCount(),
                reminder.failReason());
    }
}