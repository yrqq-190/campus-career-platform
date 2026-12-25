package com.campus.career.reminder;

import com.campus.career.common.ErrorCode;
import java.time.OffsetDateTime;
import java.util.List;
import org.springframework.stereotype.Service;

/**
 * M6 定时扫描与发送业务层（T18b），对应 MVP2-M6-2 / MVP2-M6-3。
 *
 * <p>幂等由存储口径保证：{@link ReminderRepository#findDue} 只取 {@code PENDING} 且到期的行，
 * 成功置 {@code SENT}、取消置 {@code CANCELLED} 后下一轮不再被取到，因此重复扫描不重复发送、
 * 记录始终一条。失败先累加 retryCount 并保持 PENDING（下一个 5 分钟周期继续），
 * 达到 {@link Reminder#MAX_RETRY} 后置 FAILED 并记 REMINDER_SEND_FAILED，只更新状态不新增行。
 */
@Service
public class ReminderScanService {

    private final ReminderRepository reminderRepository;
    private final ReminderSender reminderSender;

    public ReminderScanService(ReminderRepository reminderRepository,
                               ReminderSender reminderSender) {
        this.reminderRepository = reminderRepository;
        this.reminderSender = reminderSender;
    }

    /** 单轮扫描结果：扫描到/成功/重试耗尽失败/继续重试的条数。 */
    public record ScanReport(int scanned, int sent, int failed, int retried) {
    }

    /**
     * 扫描并处理全部到期 PENDING 提醒。
     *
     * <p>只捕获 {@link ReminderSendException}（发送通道异常），不吞其它运行时异常。
     */
    public ScanReport scanDueReminders() {
        OffsetDateTime now = OffsetDateTime.now();
        List<Reminder> due = reminderRepository.findDue(now);

        int sent = 0;
        int failed = 0;
        int retried = 0;
        for (Reminder reminder : due) {
            try {
                reminderSender.send(reminder);
                reminderRepository.save(new Reminder(
                        reminder.reminderId(), reminder.interviewId(), reminder.nodeType(),
                        reminder.remindAt(), now, ReminderStatus.SENT,
                        reminder.retryCount(), reminder.failReason(), reminder.createdAt()));
                sent++;
            } catch (ReminderSendException ex) {
                int nextRetry = reminder.retryCount() + 1;
                if (nextRetry >= Reminder.MAX_RETRY) {
                    // 重试 3 次仍失败：终态 FAILED，记 REMINDER_SEND_FAILED，不新增行
                    reminderRepository.save(new Reminder(
                            reminder.reminderId(), reminder.interviewId(), reminder.nodeType(),
                            reminder.remindAt(), null, ReminderStatus.FAILED,
                            nextRetry, ErrorCode.REMINDER_SEND_FAILED.name(),
                            reminder.createdAt()));
                    failed++;
                } else {
                    // 仍在重试窗口：保持 PENDING，retryCount+1，等下一个 5 分钟周期
                    reminderRepository.save(new Reminder(
                            reminder.reminderId(), reminder.interviewId(), reminder.nodeType(),
                            reminder.remindAt(), null, ReminderStatus.PENDING,
                            nextRetry, ErrorCode.REMINDER_SEND_FAILED.name(),
                            reminder.createdAt()));
                    retried++;
                }
            }
        }
        return new ScanReport(due.size(), sent, failed, retried);
    }
}