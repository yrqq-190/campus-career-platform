package com.campus.career.application;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/**
 * D-5 岗位编码映射（mysql profile）：启动时按 {@code job} 表行序建立
 * {@code J001→1 / J002→2 / J003→3} 静态只读映射，运行期不再查库。
 *
 * <p>依据 {@code plans/mvp2-plan.md} T16 行、{@code spec/mvp2-scope.md} §七、
 * {@code docs/architecture/mvp2-migration-plan.md} D-5：
 * job 行数与映射表长度不一致直接启动失败（快速失败，不降级为「映射不到就跳过」）；
 * 解析失败由调用方返回 400 {@code INVALID_JOB_ID} 且不写库。
 */
@Component
@Profile("mysql")
public class JobIdResolver {

    private static final List<String> CODES = List.of("J001", "J002", "J003");

    private final Map<String, Long> mapping;

    public JobIdResolver(JobIdRowMapper rowMapper) {
        List<Long> ids = rowMapper.findAllIds();
        if (ids == null || ids.size() != CODES.size()) {
            throw new IllegalStateException(
                    "job 表行数与 JobIdResolver 映射表长度不一致（期望 " + CODES.size() + "），启动失败");
        }
        Map<String, Long> resolved = new LinkedHashMap<>();
        for (int i = 0; i < CODES.size(); i++) {
            resolved.put(CODES.get(i), ids.get(i));
        }
        this.mapping = Map.copyOf(resolved);
    }

    /** 解析失败返回空，由 {@link ApplicationService} 转 400 INVALID_JOB_ID。 */
    public Optional<Long> resolve(String jobCode) {
        return Optional.ofNullable(mapping.get(jobCode));
    }
}
