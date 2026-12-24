package com.campus.career.application;

import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

/**
 * mysql profile 下按行序读取 {@code job.id}，供 {@link JobIdResolver} 启动期建立静态映射。
 *
 * <p>与 {@code common/StudentMapper} 同一口径：只取需要的一列，不建实体、不依赖
 * MyBatis-Plus 的 BaseMapper；默认 profile 排除了 MyBatis-Plus 自动配置，本接口不注册 bean。
 */
@Mapper
public interface JobIdRowMapper {

    @Select("SELECT id FROM job ORDER BY id ASC")
    List<Long> findAllIds();
}
