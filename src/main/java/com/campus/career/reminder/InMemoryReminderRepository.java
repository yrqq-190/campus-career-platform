package com.campus.career.reminder;

import java.time.OffsetDateTime;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.function.Supplier;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Repository;

@Repository
@Profile("!mysql")
public class InMemoryReminderRepository implements ReminderRepository {

    private record NodeKey(String interviewId, ReminderNodeType nodeType) {
    }

    private final Map<NodeKey, Reminder> reminders = new HashMap<>();
    private int sequence;

    @Override
    public synchronized boolean insertIfAbsent(Reminder reminder) {
        NodeKey key = new NodeKey(reminder.interviewId(), reminder.nodeType());
        if (reminders.containsKey(key)) {
            return false;
        }
        String id = reminder.reminderId() == null ? "rmd_%03d".formatted(++sequence) : reminder.reminderId();
        reminders.put(key, new Reminder(id, reminder.interviewId(), reminder.nodeType(),
                reminder.remindAt(), reminder.sentAt(), reminder.status(), reminder.retryCount(),
                reminder.failReason(), reminder.createdAt()));
        return true;
    }

    @Override
    public synchronized Reminder save(Reminder reminder) {
        NodeKey key = new NodeKey(reminder.interviewId(), reminder.nodeType());
        if (reminders.replace(key, reminder) == null) {
            throw new IllegalStateException("Cannot update a missing reminder");
        }
        return reminder;
    }

    @Override
    public synchronized List<Reminder> findDue(OffsetDateTime now) {
        return reminders.values().stream()
                .filter(reminder -> reminder.isDue(now))
                .sorted(Comparator.comparing(Reminder::remindAt))
                .toList();
    }

    @Override
    public synchronized <T> Optional<T> processDue(Reminder candidate, OffsetDateTime now,
                                                            Function<Reminder, T> process) {
        return findByInterviewAndNode(candidate.interviewId(), candidate.nodeType())
                .filter(reminder -> reminder.isDue(now))
                .map(process);
    }

    @Override
    public synchronized List<Reminder> findByInterview(String interviewId) {
        return reminders.values().stream()
                .filter(reminder -> reminder.interviewId().equals(interviewId))
                .sorted(Comparator.comparing(Reminder::nodeType))
                .toList();
    }

    @Override
    public synchronized Optional<Reminder> findByInterviewAndNode(String interviewId, ReminderNodeType nodeType) {
        return Optional.ofNullable(reminders.get(new NodeKey(interviewId, nodeType)));
    }

    @Override
    public synchronized <T> T inEdit(Supplier<T> edit) {
        return edit.get();
    }

    @Override
    public synchronized int countByInterview(String interviewId) {
        return findByInterview(interviewId).size();
    }
}
