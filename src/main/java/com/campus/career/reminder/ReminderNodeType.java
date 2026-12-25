package com.campus.career.reminder;

import java.time.OffsetDateTime;

/**
 * M6 五级提醒节点，口径与 spec/module-06-interview-reminder.md 节点表、
 * spec/mvp2-scope.md §4.2 一致。
 *
 * <p>计算基准：D3/D1/M30 按面试开始时间；H2_DEPARTURE 按出发时间（缺失按开始时间，AC-8）；
 * POST_REVIEW 按开始时间后 2 小时。禁止引入第二种幂等键（如加 date 维度）。
 */
public enum ReminderNodeType {

    /** 前 3 天：startTime - 3 天 */
    D3,
    /** 前 1 天：startTime - 1 天 */
    D1,
    /** 前 2 小时：departureTime - 2 小时；出发时间缺失按 startTime - 2 小时（AC-8） */
    H2_DEPARTURE,
    /** 前 30 分钟：startTime - 30 分钟 */
    M30,
    /** 结束后复盘：startTime + 2 小时 */
    POST_REVIEW;

    /**
     * 计算节点计划触发时间。
     *
     * @param startTime     面试开始时间，非空
     * @param departureTime 出发时间，可为 null
     * @return 该节点的计划提醒时间
     */
    public OffsetDateTime triggerAt(OffsetDateTime startTime, OffsetDateTime departureTime) {
        return switch (this) {
            case D3 -> startTime.minusDays(3);
            case D1 -> startTime.minusDays(1);
            case H2_DEPARTURE ->
                    (departureTime != null ? departureTime : startTime).minusHours(2);
            case M30 -> startTime.minusMinutes(30);
            case POST_REVIEW -> startTime.plusHours(2);
        };
    }
}