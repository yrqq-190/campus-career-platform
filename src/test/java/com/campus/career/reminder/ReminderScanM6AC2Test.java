package com.campus.career.reminder;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.OffsetDateTime;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * T18b（Issue #215）单元测试：MVP2-M6-2 到期发送成功 / 失败重试 ≤3 次后 REMINDER_SEND_FAILED。
 *
 * <p>纯单元装配内存仓储 + 可控发送器，不依赖 Spring 与真实 5 分钟等待。
 */
class ReminderScanM6AC2Test {

    private static final String INTERVIEW_ID = "itv_001";

    private InMemoryReminderRepository repository;
    private OffsetDateTime referenceNow;

    @BeforeEach
    void setUp() {
        repository = new InMemoryReminderRepository();
        referenceNow = OffsetDateTime.now();
        Reminder due = new Reminder(
                "rmd_001", INTERVIEW_ID, ReminderNodeType.M30,
                referenceNow.minusMinutes(1), null, ReminderStatus.PENDING,
                0, null, referenceNow);
        assertThat(repository.insertIfAbsent(due)).isTrue();
    }

    private Reminder stored() {
        return repository.findByInterviewAndNode(INTERVIEW_ID, ReminderNodeType.M30).orElseThrow();
    }

    @Test
    @DisplayName("MVP2-M6-2：发送成功 → 置 SENT 且写入 sentAt")
    void sendSuccessMarksSent() {
        ReminderScanService service = new ReminderScanService(repository, new FakeReminderSender(0));

        ReminderScanService.ScanReport report = service.scanDueReminders();

        assertThat(report.scanned()).isEqualTo(1);
        assertThat(report.sent()).isEqualTo(1);
        Reminder result = stored();
        assertThat(result.status()).isEqualTo(ReminderStatus.SENT);
        assertThat(result.sentAt()).isNotNull();
    }

    @Test
    @DisplayName("MVP2-M6-2：前两次失败保持 PENDING，第三次失败置 FAILED 并记 REMINDER_SEND_FAILED，不新增行")
    void retriesThreeTimesThenFailed() {
        FakeReminderSender sender = new FakeReminderSender(3);
        ReminderScanService service = new ReminderScanService(repository, sender);

        ReminderScanService.ScanReport first = service.scanDueReminders();
        assertThat(first.retried()).isEqualTo(1);
        assertThat(stored().status()).isEqualTo(ReminderStatus.PENDING);
        assertThat(stored().retryCount()).isEqualTo(1);

        service.scanDueReminders();
        assertThat(stored().retryCount()).isEqualTo(2);
        assertThat(stored().status()).isEqualTo(ReminderStatus.PENDING);

        ReminderScanService.ScanReport third = service.scanDueReminders();
        assertThat(third.failed()).isEqualTo(1);
        assertThat(stored().status()).isEqualTo(ReminderStatus.FAILED);
        assertThat(stored().failReason()).isEqualTo("REMINDER_SEND_FAILED");
        assertThat(stored().retryCount()).isEqualTo(3);
        // 只更新状态，不新增行
        assertThat(repository.countByInterview(INTERVIEW_ID)).isEqualTo(1);

        // FAILED 为终态，后续扫描不再取到
        ReminderScanService.ScanReport fourth = service.scanDueReminders();
        assertThat(fourth.scanned()).isZero();
        assertThat(sender.callCount()).isEqualTo(3);
    }
}