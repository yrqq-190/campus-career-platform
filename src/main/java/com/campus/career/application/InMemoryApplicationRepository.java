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
 *
 * <p>用 {@code studentJobIndex} 模拟 {@code uk_app_student_job (student_id, job_id)} 唯一约束：
 * 插入前 {@code putIfAbsent}，并发下只有一个请求能成功，其余走 409 ALREADY_APPLIED。
 */
@Repository
public class InMemoryApplicationRepository implements ApplicationRepository {

    private final ConcurrentMap<String, JobApplication> applications = new ConcurrentHashMap<>();
    private final ConcurrentMap<String, String> studentJobIndex = new ConcurrentHashMap<>();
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
    public Optional<JobApplication> findByStudentAndJob(String studentId, String jobId) {
        String applicationId = studentJobIndex.get(indexKey(studentId, jobId));
        return applicationId == null ? Optional.empty() : findById(applicationId);
    }

    @Override
    public synchronized boolean insertIfAbsent(JobApplication application) {
        String key = indexKey(application.studentId(), application.jobId());
        if (studentJobIndex.putIfAbsent(key, application.applicationId()) != null) {
            return false;
        }
        applications.put(application.applicationId(), application);
        return true;
    }

    @Override
    public synchronized boolean updateWithVersion(JobApplication application, int expectedVersion) {
        JobApplication current = applications.get(application.applicationId());
        if (current == null || current.version() != expectedVersion) {
            return false;
        }
        applications.put(application.applicationId(), application);
        return true;
    }

    @Override
    public String nextId() {
        return String.format("A%03d", sequence.incrementAndGet());
    }

    private String indexKey(String studentId, String jobId) {
        return studentId + "\u0000" + jobId;
    }
}
