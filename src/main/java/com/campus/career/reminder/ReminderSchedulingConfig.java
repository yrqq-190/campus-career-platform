package com.campus.career.reminder;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * 开启 M6 定时调度。
 *
 * <p>放在 reminder 包内，避免改动主应用类 CareerApplication；仅启用 Spring 调度能力，
 * 具体任务由 {@link ReminderScheduledScanner} 承载。
 */
@Configuration
@EnableScheduling
public class ReminderSchedulingConfig {
}