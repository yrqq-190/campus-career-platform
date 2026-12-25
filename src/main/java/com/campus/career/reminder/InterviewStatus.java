package com.campus.career.reminder;

/**
 * M6 面试登记状态，编码与 spec/mvp2-scope.md §4.2 一致。
 *
 * <p>SCHEDULED 已登记，RESCHEDULED 改期，CANCELLED 取消（统一双 L），ARCHIVED 结束归档。
 * 存储英文编码，中文只进 message 与前端展示。
 */
public enum InterviewStatus {
    SCHEDULED,
    RESCHEDULED,
    CANCELLED,
    ARCHIVED
}