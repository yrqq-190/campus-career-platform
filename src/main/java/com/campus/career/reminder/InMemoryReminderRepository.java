package com.campus.career.reminder;

import java.time.OffsetDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.atomic.AtomicInteger;
import org.springframework.stereotype.Repository;

/**
 * 默认 profile 的提醒任务内存仓储，与 M4 内存仓储同一口径。
 *
 * <p>用 {@code nodeIndex} 模拟唯一约束 uk_reminder_interview_node(interview_id, node_type)：
 * 插入前 putIfAbsent，并发下同一节点只有一条；{@link #save} 按同一行 UPDATE 覆盖，
 * 保留原 reminderId，不新增行。{@link #findDue} 只返回 PENDING 到期行，
 * SENT/CANCELLED 不会被再次扫到（幂等）。
 */
@Repository
public class InMemoryReminderRepository implements ReminderRepository {

    private final ConcurrentMap<String, Reminder> reminders = new ConcurrentHashMap<>();
    private final ConcurrentMap<String, String> nodeIndex = new ConcurrentHashMap<>();
    private final AtomicInteger sequence = new AtomicInteger();

    @Override
    public synchronized boolean insertIfAbsent(Reminder reminder) {
        String key = nodeKey(reminder.interviewId(), reminder.nodeType());
        if (nodeIndex.putIfAbsent(key, reminder.reminderId()) != null) {
            return false;
        }
        reminders.put(reminder.reminderId(), reminder);
        return true;
    }

    @Override
    public synchronized Reminder save(Reminder reminder) {
        String key = nodeKey(reminder.interviewId(), reminder.nodeType());
        String existingId = nodeIndex.get(key);
        Reminder toStore = reminder;
        if (existingId != null && !existingId.equals(reminder.reminderId())) {
            // 同一唯一键已存在：UPDATE 覆盖同一行，保留原标识，不新增行
            toStore = new Reminder(existingId, reminder.interviewId(), reminder.nodeType(),
                    reminder.remindAt(), reminder.sentAt(), reminder.status(),
                    reminder.retryCount(), reminder.failReason(), reminder.createdAt());
        }
        reminders.put(toStore.reminderId(), toStore);
        nodeIndex.put(key, toStore.reminderId());
        return toStore;
    }

    @Override
    public List<Reminder> findDue(OffsetDateTime now) {
        return reminders.values().stream()
                .filter(reminder -> reminder.status() == ReminderStatus.PENDING)
                .filter(reminder -> !reminder.remindAt().isAfter(now))
                .sorted(Comparator.comparing(Reminder::remindAt))
                .toList();
    }

    @Override
    public List<Reminder> findByInterview(String interviewId) {
        return reminders.values().stream()
                .filter(reminder -> reminder.interviewId().equals(interviewId))
                .sorted(Comparator.comparingInt(reminder -> reminder.nodeType().ordinal()))
                .toList();
    }

    @Override
    public Optional<Reminder> findByInterviewAndNode(String interviewId,
                                                     ReminderNodeType nodeType) {
        String id = nodeIndex.get(nodeKey(interviewId, nodeType));
        return id == null ? Optional.empty() : Optional.of(reminders.get(id));
    }

    @Override
    public int countByInterview(String interviewId) {
        return (int) reminders.values().stream()
                .filter(reminder -> reminder.interviewId().equals(interviewId))
                .count();
    }

    @Override
    public String nextId() {
        return "rmd_%03d".formatted(sequence.incrementAndGet());
    }

    private String nodeKey(String interviewId, ReminderNodeType nodeType) {
        return interviewId + "\u0000" + nodeType.name();
    }
}