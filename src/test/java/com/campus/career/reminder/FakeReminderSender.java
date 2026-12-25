package com.campus.career.reminder;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 测试用可控发送器：前 {@code failUntilCall} 次调用抛失败，之后成功。
 *
 * <p>非 Spring bean，纯单元测试手动装配，避免与默认 LoggingReminderSender 冲突。
 */
class FakeReminderSender implements ReminderSender {

    private final AtomicInteger calls = new AtomicInteger();
    private final int failUntilCall;
    private final List<Reminder> sentReminders = new ArrayList<>();

    FakeReminderSender(int failUntilCall) {
        this.failUntilCall = failUntilCall;
    }

    @Override
    public void send(Reminder reminder) {
        int sequence = calls.incrementAndGet();
        if (sequence <= failUntilCall) {
            throw new ReminderSendException("模拟发送失败 sequence=" + sequence);
        }
        sentReminders.add(reminder);
    }

    int callCount() {
        return calls.get();
    }

    List<Reminder> sentReminders() {
        return List.copyOf(sentReminders);
    }
}