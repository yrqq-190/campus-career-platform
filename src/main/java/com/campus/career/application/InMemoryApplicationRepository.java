package com.campus.career.application;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.atomic.AtomicInteger;
import org.springframework.stereotype.Repository;

/**
 * 默认 profile 的内存仓储（应用生命周期内有效），与 M5 / M7 当前的内存实现同一口径；
 * 落库实现待 T13 迁移与 T16 的 jobId 映射就绪后替换。
 */
@Repository
public class InMemoryApplicationRepository implements ApplicationRepository {

    private final ConcurrentMap<String, JobApplication> applications = new ConcurrentHashMap<>();
    private final AtomicInteger sequence = new AtomicInteger();

    @Override
    public Optional<JobApplication> findById(String applicationId) {
        return Optional.ofNullable(applications.get(applicationId));
    }

    @Override
    public List<JobApplication> findByStudent(String studentId) {
        return applications.values().stream()
                .filter(application -> application.studentId().equals(studentId))
                .sorted(Comparator.comparing(JobApplication::applicationId))
                .toList();
    }

    @Override
    public void save(JobApplication application) {
        applications.put(application.applicationId(), application);
    }

    @Override
    public String nextId() {
        return String.format("A%03d", sequence.incrementAndGet());
    }
}
