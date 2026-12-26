package com.campus.career.reminder;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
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

    @Test
    void overlappingScannersSendOnlyOnce() throws Exception {
        CyclicBarrier snapshotsRead = new CyclicBarrier(2);
        InMemoryReminderRepository repository = new InMemoryReminderRepository() {
            @Override
            public List<Reminder> findDue(OffsetDateTime now) {
                List<Reminder> snapshot = super.findDue(now);
                try {
                    snapshotsRead.await(5, TimeUnit.SECONDS);
                } catch (Exception ex) {
                    throw new AssertionError("Both scanners must see the same due row", ex);
                }
                return snapshot;
            }
        };
        OffsetDateTime now = OffsetDateTime.now();
        repository.insertIfAbsent(new Reminder(
                "rmd_001", "itv_001", ReminderNodeType.D1,
                now.minusMinutes(1), null, ReminderStatus.PENDING, 0, null, now));
        AtomicInteger sends = new AtomicInteger();
        ReminderSender sender = reminder -> sends.incrementAndGet();
        ReminderScanService first = new ReminderScanService(repository, sender);
        ReminderScanService second = new ReminderScanService(repository, sender);

        var executor = Executors.newFixedThreadPool(2);
        try {
            var firstScan = executor.submit(() -> first.scanDueReminders(now));
            var secondScan = executor.submit(() -> second.scanDueReminders(now));
            assertThat(firstScan.get(10, TimeUnit.SECONDS).sent()
                    + secondScan.get(10, TimeUnit.SECONDS).sent()).isEqualTo(1);
        } finally {
            executor.shutdownNow();
        }
        assertThat(sends.get()).isEqualTo(1);
        assertThat(repository.countByInterview("itv_001")).isEqualTo(1);
    }
}
