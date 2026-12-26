package com.campus.career.reminder;

import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import org.springframework.context.annotation.Profile;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.support.TransactionTemplate;

@Repository
@Profile("mysql")
public class JdbcReminderRepository implements ReminderRepository {

    private static final RowMapper<Reminder> MAP_ROW = (row, index) -> new Reminder(
            row.getString("id"), row.getString("interview_id"),
            ReminderNodeType.valueOf(row.getString("node_type")),
            ReminderDatabaseTime.fromDatabase(row.getObject("remind_at", LocalDateTime.class)),
            ReminderDatabaseTime.fromDatabase(row.getObject("sent_at", LocalDateTime.class)),
            ReminderStatus.valueOf(row.getString("status")), row.getInt("retry_count"),
            row.getString("fail_reason"),
            ReminderDatabaseTime.fromDatabase(row.getObject("created_at", LocalDateTime.class)));

    private final JdbcTemplate jdbc;
    private final TransactionTemplate transactions;

    public JdbcReminderRepository(JdbcTemplate jdbc, TransactionTemplate transactions) {
        this.jdbc = jdbc;
        this.transactions = transactions;
    }

    @Override
    public boolean insertIfAbsent(Reminder reminder) {
        try {
            jdbc.update("""
                    INSERT INTO reminder (interview_id, node_type, remind_at, sent_at, status,
                                          retry_count, fail_reason, created_at)
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                    """, Long.parseLong(reminder.interviewId()), reminder.nodeType().name(),
                    ReminderDatabaseTime.toDatabase(reminder.remindAt()),
                    ReminderDatabaseTime.toDatabase(reminder.sentAt()), reminder.status().name(),
                    reminder.retryCount(), reminder.failReason(),
                    ReminderDatabaseTime.toDatabase(reminder.createdAt()));
            return true;
        } catch (DuplicateKeyException ex) {
            return false;
        }
    }

    @Override
    public Reminder save(Reminder reminder) {
        jdbc.update("""
                UPDATE reminder SET remind_at = ?, sent_at = ?, status = ?, retry_count = ?, fail_reason = ?
                WHERE interview_id = ? AND node_type = ?
                """, ReminderDatabaseTime.toDatabase(reminder.remindAt()),
                ReminderDatabaseTime.toDatabase(reminder.sentAt()), reminder.status().name(),
                reminder.retryCount(), reminder.failReason(),
                Long.parseLong(reminder.interviewId()), reminder.nodeType().name());
        return reminder;
    }

    @Override
    public List<Reminder> findDue(OffsetDateTime now) {
        LocalDateTime cutoff = ReminderDatabaseTime.toDatabase(now);
        return jdbc.query("""
                SELECT * FROM reminder WHERE status = 'PENDING' AND remind_at <= ?
                UNION ALL
                SELECT * FROM reminder WHERE status = 'FAILED' AND remind_at <= ? AND retry_count < ?
                ORDER BY remind_at, id
                """, MAP_ROW, cutoff, cutoff, Reminder.MAX_RETRY);
    }

    @Override
    public <T> Optional<T> processDue(Reminder candidate, OffsetDateTime now,
                                                Function<Reminder, T> process) {
        return transactions.execute(status -> findNode(candidate.interviewId(), candidate.nodeType(), true)
                .filter(reminder -> reminder.isDue(now))
                .map(process));
    }

    @Override
    public List<Reminder> findByInterview(String interviewId) {
        return jdbc.query("SELECT * FROM reminder WHERE interview_id = ?", MAP_ROW, Long.parseLong(interviewId))
                .stream().sorted(Comparator.comparing(Reminder::nodeType)).toList();
    }

    @Override
    public Optional<Reminder> findByInterviewAndNode(String interviewId, ReminderNodeType nodeType) {
        return findNode(interviewId, nodeType, false);
    }

    @Override
    public Optional<Reminder> findNodeForUpdate(String interviewId, ReminderNodeType nodeType) {
        return findNode(interviewId, nodeType, true);
    }

    private Optional<Reminder> findNode(String interviewId, ReminderNodeType nodeType, boolean lock) {
        String sql = "SELECT * FROM reminder WHERE interview_id = ? AND node_type = ?";
        if (lock) {
            sql += " FOR UPDATE";
        }
        return jdbc.query(sql, MAP_ROW, Long.parseLong(interviewId), nodeType.name()).stream().findFirst();
    }

    @Override
    public int countByInterview(String interviewId) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM reminder WHERE interview_id = ?",
                Integer.class, Long.parseLong(interviewId));
    }
}
