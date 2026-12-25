package com.campus.career.reminder;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import java.util.function.Supplier;

public interface ReminderRepository {

    boolean insertIfAbsent(Reminder reminder);

    /** Update an existing node without changing its identity. */
    Reminder save(Reminder reminder);

    List<Reminder> findDue(OffsetDateTime now);

    /** Recheck eligibility under the same lock used for sending and updating the node. */
    <T> Optional<T> processDue(Reminder candidate, OffsetDateTime now,
                                        Function<Reminder, T> process);

    List<Reminder> findByInterview(String interviewId);

    Optional<Reminder> findByInterviewAndNode(String interviewId, ReminderNodeType nodeType);

    default Optional<Reminder> findNodeForUpdate(String interviewId, ReminderNodeType nodeType) {
        return findByInterviewAndNode(interviewId, nodeType);
    }

    default <T> T inEdit(Supplier<T> edit) {
        return edit.get();
    }

    int countByInterview(String interviewId);
}
