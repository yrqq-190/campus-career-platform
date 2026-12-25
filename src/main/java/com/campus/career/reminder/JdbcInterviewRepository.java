package com.campus.career.reminder;

import com.campus.career.common.BusinessException;
import com.campus.career.common.ErrorCode;
import com.campus.career.common.StudentDirectory;
import java.sql.PreparedStatement;
import java.sql.Statement;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Repository;

@Repository
@Profile("mysql")
public class JdbcInterviewRepository implements InterviewRepository {

    private static final String SELECT = """
            SELECT i.*, (SELECT s.student_no FROM student s WHERE s.id = i.student_id) AS student_no
            FROM interview i
            """;
    private static final RowMapper<Interview> MAP_ROW = (row, index) -> {
        var departure = ReminderDatabaseTime.fromDatabase(row.getObject("departure_time", LocalDateTime.class));
        return new Interview(row.getString("id"), row.getString("student_no"), row.getString("company"),
                row.getString("position"), row.getString("location"), row.getString("format"),
                ReminderDatabaseTime.fromDatabase(row.getObject("start_time", LocalDateTime.class)),
                departure, InterviewStatus.valueOf(row.getString("status")), departure == null,
                ReminderDatabaseTime.fromDatabase(row.getObject("created_at", LocalDateTime.class)),
                ReminderDatabaseTime.fromDatabase(row.getObject("updated_at", LocalDateTime.class)));
    };

    private final JdbcTemplate jdbc;
    private final StudentDirectory students;

    public JdbcInterviewRepository(JdbcTemplate jdbc, StudentDirectory students) {
        this.jdbc = jdbc;
        this.students = students;
    }

    @Override
    public Interview save(Interview interview) {
        String id = interview.interviewId();
        if (id == null) {
            long student = students.findInternalId(interview.studentId())
                    .orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND));
            GeneratedKeyHolder key = new GeneratedKeyHolder();
            jdbc.update(connection -> {
                PreparedStatement insert = connection.prepareStatement("""
                        INSERT INTO interview (student_id, company, position, location, format,
                                               start_time, departure_time, status, created_at, updated_at)
                        VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                        """, Statement.RETURN_GENERATED_KEYS);
                insert.setLong(1, student);
                insert.setString(2, interview.company());
                insert.setString(3, interview.position());
                insert.setString(4, interview.location());
                insert.setString(5, interview.format());
                insert.setObject(6, ReminderDatabaseTime.toDatabase(interview.startTime()));
                insert.setObject(7, ReminderDatabaseTime.toDatabase(interview.departureTime()));
                insert.setString(8, interview.status().name());
                insert.setObject(9, ReminderDatabaseTime.toDatabase(interview.createdAt()));
                insert.setObject(10, ReminderDatabaseTime.toDatabase(interview.updatedAt()));
                return insert;
            }, key);
            return findById(key.getKey().toString()).orElseThrow();
        }
        jdbc.update("""
                UPDATE interview SET start_time = ?, departure_time = ?, status = ?, updated_at = ?
                WHERE id = ?
                """, ReminderDatabaseTime.toDatabase(interview.startTime()),
                ReminderDatabaseTime.toDatabase(interview.departureTime()), interview.status().name(),
                ReminderDatabaseTime.toDatabase(interview.updatedAt()), Long.parseLong(id));
        return findById(id).orElseThrow();
    }

    @Override
    public Optional<Interview> findById(String interviewId) {
        return findById(interviewId, " WHERE i.id = ?");
    }

    @Override
    public Optional<Interview> findByIdForUpdate(String interviewId) {
        return findById(interviewId, " WHERE i.id = ? FOR UPDATE");
    }

    private Optional<Interview> findById(String interviewId, String condition) {
        long id;
        try {
            id = Long.parseLong(interviewId);
        } catch (NumberFormatException ex) {
            return Optional.empty();
        }
        return jdbc.query(SELECT + condition, MAP_ROW, id).stream().findFirst();
    }

    @Override
    public List<Interview> findByStudent(String studentId) {
        return jdbc.query(SELECT + " WHERE i.student_id = (SELECT s.id FROM student s WHERE s.student_no = ?) ORDER BY i.id", MAP_ROW, studentId);
    }
}
