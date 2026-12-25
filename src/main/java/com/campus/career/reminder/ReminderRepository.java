package com.campus.career.reminder;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;

/**
 * M6 提醒任务的存储端口。
 *
 * <p>幂等键 {@code (interviewId, nodeType)} 对应唯一约束 uk_reminder_interview_node：
 * {@link #insertIfAbsent} 承载登记期的唯一约束冲突，{@link #save} 按同一行 UPDATE 覆盖
 * （改期/取消/扫描回写），不删除不重插。{@link #findDue} 只取 PENDING，
 * 命中索引 idx_reminder_due(status, remind_at)，SENT/CANCELLED 不会被重复扫到。
 */
public interface ReminderRepository {

    /**
     * 原子插入；同一 {@code (interviewId, nodeType)} 已存在时返回 false，不覆盖旧记录。
     * 模拟数据库唯一约束拦截重复触发。
     */
    boolean insertIfAbsent(Reminder reminder);

    /**
     * 按唯一键 UPDATE 覆盖同一行（upsert），用于改期/取消/扫描结果回写，不新增行。
     */
    Reminder save(Reminder reminder);

    /**
     * 取 {@code status = PENDING} 且 {@code remindAt <= now} 的到期提醒，按 remindAt 升序。
     */
    List<Reminder> findDue(OffsetDateTime now);

    /** 某面试的全部提醒，按节点定义顺序。 */
    List<Reminder> findByInterview(String interviewId);

    /** 按唯一键查单条提醒。 */
    Optional<Reminder> findByInterviewAndNode(String interviewId, ReminderNodeType nodeType);

    /** 某面试的提醒条数（幂等断言用）。 */
    int countByInterview(String interviewId);

    /** 生成下一个提醒标识（内存 profile 用；落库由自增主键生成）。 */
    String nextId();
}