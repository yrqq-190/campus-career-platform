package com.campus.career.application;

import java.util.List;
import java.util.Optional;

/**
 * M4 投递记录的存储端口。
 *
 * <p>内存实现用于默认 profile 与契约测试；落库实现待 T13 迁移合并后接入，
 * 服务层只依赖本接口。
 */
public interface ApplicationRepository {

    /** 按投递标识查。 */
    Optional<JobApplication> findById(String applicationId);

    /** 某学生的全部投递记录，按标识升序。 */
    List<JobApplication> findByStudent(String studentId);

    /** 写入新记录（T15 起由唯一约束 + 乐观锁方法替代）。 */
    void save(JobApplication application);

    /** 生成下一个投递标识（内存 profile 用；落库由自增主键生成）。 */
    String nextId();
}
