package com.campus.career.reminder.dto;

import com.campus.career.reminder.Interview;
import com.campus.career.reminder.Reminder;
import com.fasterxml.jackson.annotation.JsonPropertyOrder;
import java.util.List;

/**
 * 面试登记响应（architecture 4.6.1，MVP2-M6-1）。
 */
@JsonPropertyOrder({"interviewId", "status", "reminders", "baselineFallback"})
public record InterviewResponse(
        String interviewId,
        String status,
        List<NodeTriggerView> reminders,
        boolean baselineFallback) {

    public static InterviewResponse of(Interview interview, List<Reminder> reminders) {
        return new InterviewResponse(
                interview.interviewId(),
                interview.status().name(),
                reminders.stream().map(NodeTriggerView::of).toList(),
                interview.baselineFallback());
    }
}