package com.campus.career.application;

import java.util.List;
import java.util.Optional;

/**
 * M4 投递记录的存储端口。
 *
 * <p>唯一约束 {@code (student_id, job_id)} 与乐观锁 {@code version} 由实现的原子方法承载：
 * {@link #insertIfAbsent} 模拟数据库唯一约束冲突，{@link #updateWithVersion} 模拟
 * {@code UPDATE ... WHERE id = ? AND version = ?}。
 */
public interface ApplicationRepository {

    /** 按投递标识查。 */
    Optional<JobApplication> findById(String applicationId);

    /** 某学生的全部投递记录，按标识升序。 */
    List<JobApplication> findByStudent(String studentId);

    /** 按学生 + 岗位查（唯一键口径）。 */
    Optional<JobApplication> findByStudentAndJob(String studentId, String jobId);

    /**
     * 原子插入；同一学生同一岗位已存在时返回 {@code false}，不覆盖旧记录。
     */
    boolean insertIfAbsent(JobApplication application);

    /**
     * 乐观锁更新：仅当当前记录 {@code version} 等于 {@code expectedVersion} 时写入并返回 true；
     * 否则返回 false，状态保持不变。
     */
    boolean updateWithVersion(JobApplication application, int expectedVersion);

    /** 生成下一个投递标识（内存 profile 用；落库由自增主键生成）。 */
    String nextId();
}
