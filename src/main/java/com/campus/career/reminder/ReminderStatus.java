package com.campus.career.reminder;

/**
 * M6 提醒任务状态，编码与 spec/mvp2-scope.md §二、§4.2 一致。
 *
 * <p>PENDING 待发送，SENT 已发送，FAILED 重试耗尽失败，CANCELLED 改期/取消失效。
 * 定时扫描只取 PENDING，SENT/CANCELLED 不会被再次扫到，天然不重复触发。
 */
public enum ReminderStatus {
    PENDING,
    SENT,
    FAILED,
    CANCELLED
}