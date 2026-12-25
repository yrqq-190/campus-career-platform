package com.campus.career.reminder;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.atomic.AtomicInteger;
import org.springframework.stereotype.Repository;

/**
 * 默认 profile 的面试登记内存仓储，应用生命周期内有效，与 M4/M7 内存实现同一口径。
 * mysql profile 下由 MyBatis 实现替换本端口。
 */
@Repository
public class InMemoryInterviewRepository implements InterviewRepository {

    private final ConcurrentMap<String, Interview> interviews = new ConcurrentHashMap<>();
    private final AtomicInteger sequence = new AtomicInteger();

    @Override
    public Interview save(Interview interview) {
        interviews.put(interview.interviewId(), interview);
        return interview;
    }

    @Override
    public Optional<Interview> findById(String interviewId) {
        return Optional.ofNullable(interviews.get(interviewId));
    }

    @Override
    public List<Interview> findByStudent(String studentId) {
        return interviews.values().stream()
                .filter(interview -> interview.studentId().equals(studentId))
                .sorted(Comparator.comparing(Interview::interviewId))
                .toList();
    }

    @Override
    public String nextId() {
        return "itv_%03d".formatted(sequence.incrementAndGet());
    }
}