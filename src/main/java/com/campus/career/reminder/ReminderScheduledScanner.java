package com.campus.career.reminder;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * M6 提醒定时扫描器：按固定间隔触发 {@link ReminderScanService#scanDueReminders()}。
 *
 * <p>默认 1 分钟一轮（各节点独立保存下次重试时间），可通过 {@code career.reminder.scan-delay-ms}
 * 覆盖以便测试。扫描本身不做业务判定，全部幂等/重试逻辑在服务层。
 */
@Component
public class ReminderScheduledScanner {

    private static final Logger log = LoggerFactory.getLogger(ReminderScheduledScanner.class);

    private final ReminderScanService scanService;

    public ReminderScheduledScanner(ReminderScanService scanService) {
        this.scanService = scanService;
    }

    @Scheduled(fixedDelayString = "${career.reminder.scan-delay-ms:60000}")
    public void scan() {
        ReminderScanService.ScanReport report = scanService.scanDueReminders();
        if (report.scanned() > 0) {
            log.info("提醒扫描完成 scanned={} sent={} failed={} retried={}",
                    report.scanned(), report.sent(), report.failed(), report.retried());
        }
    }
}
