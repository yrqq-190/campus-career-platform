package com.campus.career.reminder.dto;

import com.campus.career.reminder.Reminder;
import com.fasterxml.jackson.annotation.JsonPropertyOrder;
import java.util.List;

/**
 * 某面试的提醒任务列表响应（architecture 4.6.3）。
 */
@JsonPropertyOrder({"interviewId", "reminders"})
public record ReminderListResponse(
        String interviewId,
        List<ReminderStatusView> reminders) {

    public static ReminderListResponse of(String interviewId, List<Reminder> reminders) {
        return new ReminderListResponse(
                interviewId,
                reminders.stream().map(ReminderStatusView::of).toList());
    }
}