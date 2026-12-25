package com.campus.career.reminder;

import com.campus.career.common.ErrorCode;
import java.time.OffsetDateTime;
import java.util.function.Supplier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

@Service
public class ReminderScanService {

    private static final Logger log = LoggerFactory.getLogger(ReminderScanService.class);

    private final ReminderRepository reminderRepository;
    private final ReminderSender reminderSender;

    public ReminderScanService(ReminderRepository reminderRepository, ReminderSender reminderSender) {
        this.reminderRepository = reminderRepository;
        this.reminderSender = reminderSender;
    }

    public record ScanReport(int scanned, int sent, int failed, int retried) {
    }

    private enum Outcome { SENT, EXHAUSTED, RETRY_SCHEDULED }

    public ScanReport scanDueReminders() {
        return scanDueReminders(OffsetDateTime::now);
    }

    ScanReport scanDueReminders(OffsetDateTime now) {
        return scanDueReminders(() -> now);
    }

    private ScanReport scanDueReminders(Supplier<OffsetDateTime> clock) {
        OffsetDateTime now = clock.get();
        int sent = 0;
        int failed = 0;
        int retried = 0;
        for (Reminder candidate : reminderRepository.findDue(now)) {
            Outcome result = reminderRepository.processDue(
                    candidate, now, reminder -> send(reminder, clock)).orElse(null);
            if (result == Outcome.SENT) {
                sent++;
            } else if (result == Outcome.EXHAUSTED) {
                failed++;
            } else if (result == Outcome.RETRY_SCHEDULED) {
                retried++;
            }
        }
        return new ScanReport(sent + failed + retried, sent, failed, retried);
    }

    private Outcome send(Reminder reminder, Supplier<OffsetDateTime> clock) {
        try {
            reminderSender.send(reminder);
        } catch (ReminderSendException ex) {
            int attempts = reminder.retryCount() + 1;
            boolean exhausted = attempts >= Reminder.MAX_RETRY;
            OffsetDateTime retryAt = clock.get().plusMinutes(Reminder.RETRY_INTERVAL_MINUTES);
            if (retryAt.getNano() != 0) {
                retryAt = retryAt.plusSeconds(1).withNano(0);
            }
            OffsetDateTime nextAttempt = exhausted
                    ? reminder.remindAt() : retryAt;
            String code = exhausted ? ErrorCode.REMINDER_SEND_FAILED.name() : null;
            reminderRepository.save(new Reminder(
                    reminder.reminderId(), reminder.interviewId(), reminder.nodeType(),
                    nextAttempt, null, ReminderStatus.FAILED, attempts, code, reminder.createdAt()));
            if (exhausted) {
                log.warn("{} interviewId={} nodeType={}", code, reminder.interviewId(), reminder.nodeType());
            }
            return exhausted ? Outcome.EXHAUSTED : Outcome.RETRY_SCHEDULED;
        }

        reminderRepository.save(new Reminder(
                reminder.reminderId(), reminder.interviewId(), reminder.nodeType(),
                reminder.remindAt(), clock.get(), ReminderStatus.SENT, reminder.retryCount(), null,
                reminder.createdAt()));
        return Outcome.SENT;
    }
}
