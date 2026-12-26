package com.campus.career.dashboard;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * MVP2-M8-1 分区隔离单元测试：单分区数据源抛错只把该分区标 FAILED，
 * 其余分区照常返回 OK / EMPTY，不阻断整份看板。
 */
class DashboardServiceSectionIsolationTest {

    @Test
    @DisplayName("MVP2-M8-1：单分区数据源失败 → 仅该分区 FAILED + retryable=true，其余不受影响")
    void oneFailingSectionDoesNotAffectOthers() {
        SectionLoader failingProfile = new FakeLoader(DashboardSection.PROFILE, null) {
            @Override
            public Object load(String studentId) {
                throw new IllegalStateException("source down");
            }
        };
        DashboardService service = new DashboardService(List.of(
                failingProfile,
                new FakeLoader(DashboardSection.APPLICATIONS, "applications-data"),
                new FakeLoader(DashboardSection.INTERVIEWS, null),
                new FakeLoader(DashboardSection.REVIEWS, "reviews-data")));

        DashboardView view = service.dashboard("s_iso", null, null);

        assertThat(view.sections()).hasSize(4);
        DashboardSectionView profile = section(view, "profile");
        assertThat(profile.status()).isEqualTo(SectionStatus.FAILED);
        assertThat(profile.data()).isNull();
        assertThat(profile.retryable()).isTrue();

        assertThat(section(view, "applications").status()).isEqualTo(SectionStatus.OK);
        assertThat(section(view, "applications").data()).isEqualTo("applications-data");
        assertThat(section(view, "applications").retryable()).isNull();

        assertThat(section(view, "interviews").status()).isEqualTo(SectionStatus.EMPTY);
        assertThat(section(view, "interviews").data()).isNull();

        assertThat(section(view, "reviews").status()).isEqualTo(SectionStatus.OK);
        assertThat(section(view, "reviews").data()).isEqualTo("reviews-data");
    }

    private static DashboardSectionView section(DashboardView view, String code) {
        return view.sections().stream()
                .filter(s -> code.equals(s.section()))
                .findFirst()
                .orElseThrow();
    }

    private static class FakeLoader implements SectionLoader {
        private final DashboardSection section;
        private final Object data;

        FakeLoader(DashboardSection section, Object data) {
            this.section = section;
            this.data = data;
        }

        @Override
        public DashboardSection section() {
            return section;
        }

        @Override
        public Object load(String studentId) {
            return data;
        }
    }
}
