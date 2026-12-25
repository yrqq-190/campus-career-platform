package com.campus.career.reminder;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.OffsetDateTime;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * T18b（Issue #215）单元测试：MVP2-M6-3 重复扫描不重复发送、记录仍一条；CANCELLED 节点不被扫到。
 */
class ReminderIdempotencyM6AC3Test {

    @Test
    @DisplayName("MVP2-M6-3：同一节点已 SENT 后再次扫描，不重复发送且提醒记录仍 1 条")
    void repeatScanDoesNotResend() {
        InMemoryReminderRepository repository = new InMemoryReminderRepository();
        OffsetDateTime now = OffsetDateTime.now();
        repository.insertIfAbsent(new Reminder(
                "rmd_001", "itv_001", ReminderNodeType.D1,
                now.minusMinutes(1), null, ReminderStatus.PENDING, 0, null, now));

        FakeReminderSender sender = new FakeReminderSender(0);
        ReminderScanService service = new ReminderScanService(repository, sender);

        service.scanDueReminders();
        ReminderScanService.ScanReport second = service.scanDueReminders();

        assertThat(second.scanned()).isZero();
        assertThat(sender.callCount()).isEqualTo(1);
        assertThat(repository.countByInterview("itv_001")).isEqualTo(1);
        assertThat(repository.findByInterviewAndNode("itv_001", ReminderNodeType.D1)
                .orElseThrow().status()).isEqualTo(ReminderStatus.SENT);
    }

    @Test
    @DisplayName("边界：CANCELLED 节点即使到期也不被扫描、不发送")
    void cancelledNodeIsSkipped() {
        InMemoryReminderRepository repository = new InMemoryReminderRepository();
        OffsetDateTime now = OffsetDateTime.now();
        repository.insertIfAbsent(new Reminder(
                "rmd_002", "itv_002", ReminderNodeType.M30,
                now.minusMinutes(5), null, ReminderStatus.CANCELLED, 0, null, now));

        FakeReminderSender sender = new FakeReminderSender(0);
        ReminderScanService service = new ReminderScanService(repository, sender);

        ReminderScanService.ScanReport report = service.scanDueReminders();

        assertThat(report.scanned()).isZero();
        assertThat(sender.callCount()).isZero();
    }
}