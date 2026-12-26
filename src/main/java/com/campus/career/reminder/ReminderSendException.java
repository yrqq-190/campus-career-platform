package com.campus.career.reminder;

/**
 * 提醒发送失败异常（出站通道异常，如站内信/邮件服务不可用）。
 *
 * <p>由 {@link ReminderSender} 实现抛出，扫描服务捕获后计入重试，不直接冒泡到调度线程。
 */
public class ReminderSendException extends RuntimeException {

    public ReminderSendException(String message) {
        super(message);
    }

    public ReminderSendException(String message, Throwable cause) {
        super(message, cause);
    }
}