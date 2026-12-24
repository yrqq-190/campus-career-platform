package com.campus.career.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * T16（Issue #212）D-5 单元测试：{@code JobIdResolver} 启动期校验与运行期只读映射。
 *
 * <p>依据：{@code plans/mvp2-plan.md} T16 行 / {@code docs/architecture/mvp2-migration-plan.md} D-5：
 * 启动时按 job 表行序建 J001→1 / J002→2 / J003→3 静态映射；
 * job 行数与映射表长度不一致直接启动失败（不静默兜底）；解析失败返 400 INVALID_JOB_ID 不写库。
 */
class JobIdResolverStartupTest {

    @Test
    @DisplayName("边界：3 行 job 表 → J001→1 / J002→2 / J003→3，J009 解析为空")
    void resolvesStaticMappingByRowOrder() {
        JobIdResolver resolver = new JobIdResolver(() -> List.of(1L, 2L, 3L));

        assertThat(resolver.resolve("J001")).contains(1L);
        assertThat(resolver.resolve("J002")).contains(2L);
        assertThat(resolver.resolve("J003")).contains(3L);
        assertThat(resolver.resolve("J009")).isEmpty();
    }

    @Test
    @DisplayName("边界：job 行数少于映射表长度 → 构造即启动失败")
    void failsStartupWhenJobRowsFewerThanMapping() {
        assertThatThrownBy(() -> new JobIdResolver(() -> List.of(1L, 2L)))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("不一致");
    }

    @Test
    @DisplayName("边界：job 行数多于映射表长度 → 构造即启动失败，不静默兜底")
    void failsStartupWhenJobRowsMoreThanMapping() {
        assertThatThrownBy(() -> new JobIdResolver(() -> List.of(1L, 2L, 3L, 4L)))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("不一致");
    }
}
