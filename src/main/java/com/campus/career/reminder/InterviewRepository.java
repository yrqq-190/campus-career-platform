package com.campus.career.reminder;

import java.util.List;
import java.util.Optional;

/**
 * M6 面试登记的存储端口。
 *
 * <p>默认 profile 由内存实现承载，mysql profile 可替换为 MyBatis 实现；
 * 服务层只依赖本接口，不感知具体存储。
 */
public interface InterviewRepository {

    /** 保存（插入或更新）面试登记。 */
    Interview save(Interview interview);

    /** 按面试标识查。 */
    Optional<Interview> findById(String interviewId);

    /** 某学生的全部面试登记，按标识升序。 */
    List<Interview> findByStudent(String studentId);

    /** 生成下一个面试标识（内存 profile 用；落库由自增主键生成）。 */
    String nextId();
}