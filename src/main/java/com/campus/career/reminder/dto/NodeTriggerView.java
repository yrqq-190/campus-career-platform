package com.campus.career.reminder.dto;

import com.campus.career.reminder.Reminder;
import com.fasterxml.jackson.annotation.JsonPropertyOrder;
import java.time.OffsetDateTime;

/**
 * 提醒节点简表（登记/改期响应内联），对齐 architecture 4.6.1/4.6.2。
 */
@JsonPropertyOrder({"nodeType", "triggerAt"})
public record NodeTriggerView(String nodeType, OffsetDateTime triggerAt) {

    public static NodeTriggerView of(Reminder reminder) {
        return new NodeTriggerView(reminder.nodeType().name(), reminder.remindAt());
    }
}