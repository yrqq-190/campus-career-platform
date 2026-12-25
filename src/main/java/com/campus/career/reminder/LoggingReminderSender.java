package com.campus.career.reminder;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * 默认提醒发送实现：写日志占位（不接真实站内信/邮件通道），始终成功。
 *
 * <p>真实渠道接入后提供新的 {@link ReminderSender} 实现替换本类；
 * 本类不抛异常，因此默认扫描路径全部走 SENT。
 */
@Component
public class LoggingReminderSender implements ReminderSender {

    private static final Logger log = LoggerFactory.getLogger(LoggingReminderSender.class);

    @Override
    public void send(Reminder reminder) {
        log.info("发送面试提醒 interviewId={} node={} remindAt={}",
                reminder.interviewId(), reminder.nodeType(), reminder.remindAt());
    }
}