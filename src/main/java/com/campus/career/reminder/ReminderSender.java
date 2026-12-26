package com.campus.career.reminder;

/**
 * M6 提醒发送出站端口（站内信 + 邮件）。
 *
 * <p>默认 profile 用日志实现占位，真实渠道接入后替换本实现；扫描服务只依赖本接口，
 * 通过是否抛 {@link ReminderSendException} 判定成功/失败，保证重试与幂等逻辑可测。
 */
public interface ReminderSender {

    /**
     * 发送一条提醒。
     *
     * @throws ReminderSendException 发送失败时抛出，由扫描服务计入重试
     */
    void send(Reminder reminder);
}