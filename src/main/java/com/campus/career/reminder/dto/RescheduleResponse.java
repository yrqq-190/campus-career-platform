package com.campus.career.reminder.dto;

import com.campus.career.reminder.Interview;
import com.campus.career.reminder.Reminder;
import com.campus.career.reminder.ReminderNodeType;
import com.fasterxml.jackson.annotation.JsonPropertyOrder;
import java.util.List;

/**
 * 改期 / 取消响应（architecture 4.6.2）。
 *
 * <p>oldRemindersInvalidated 恒为 true：改期/取消都按同一行 UPDATE 覆盖；
 * newReminders 为未过期的未来节点，skippedExpiredNodes 为已过期被置 CANCELLED 的节点。
 */
@JsonPropertyOrder({"interviewId", "status", "oldRemindersInvalidated",
        "newReminders", "skippedExpiredNodes"})
public record RescheduleResponse(
        String interviewId,
        String status,
        boolean oldRemindersInvalidated,
        List<NodeTriggerView> newReminders,
        List<String> skippedExpiredNodes) {

    public static RescheduleResponse of(Interview interview,
                                       List<Reminder> activeReminders,
                                       List<ReminderNodeType> skippedNodes) {
        return new RescheduleResponse(
                interview.interviewId(),
                interview.status().name(),
                true,
                activeReminders.stream().map(NodeTriggerView::of).toList(),
                skippedNodes.stream().map(ReminderNodeType::name).toList());
    }
}