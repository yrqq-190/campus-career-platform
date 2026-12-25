package com.campus.career.reminder;

import java.time.OffsetDateTime;

/**
 * M6 提醒任务领域模型，字段对齐 db/schema.sql 的 reminder 表与 architecture 4.6.3。
 *
 * <p>幂等键为 {@code (interviewId, nodeType)}，由唯一约束 uk_reminder_interview_node 承载，
 * 不加 date 维度。{@code retryCount} 上限 3，{@code failReason} 记录 REMINDER_SEND_FAILED。
 * 改期/取消通过 UPDATE 覆盖同一行，不删除不重插。
 */
public record Reminder(
        String reminderId,
        String interviewId,
        ReminderNodeType nodeType,
        OffsetDateTime remindAt,
        OffsetDateTime sentAt,
        ReminderStatus status,
        int retryCount,
        String failReason,
        OffsetDateTime createdAt) {

    /** 重试上限，spec/module-06 AC-6：最多重试 3 次。 */
    public static final int MAX_RETRY = 3;

    /** 重试间隔 5 分钟，由调度周期承载。 */
    public static final int RETRY_INTERVAL_MINUTES = 5;
}