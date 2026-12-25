package com.campus.career.dashboard;

import com.campus.career.common.BusinessException;
import com.campus.career.common.ErrorCode;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * M8 看板分区聚合服务层（spec/mvp2-scope.md §4.3、MVP2-M8-1 / M8-2）。
 *
 * <p>四个分区各自独立加载与判定状态：{@code OK} / {@code EMPTY} / {@code FAILED}；
 * 单分区数据源抛错只将该分区标为 {@code FAILED} 并带 {@code retryable = true}，
 * 不返回编造的兜底数据，也不影响其余分区（AC-7）。
 *
 * <p>越权与分区名校验在查询之前完成，均不改变数据（spec §五）。
 */
@Service
public class DashboardService {

    private static final Logger log = LoggerFactory.getLogger(DashboardService.class);

    private final Map<DashboardSection, SectionLoader> loaders;

    public DashboardService(List<SectionLoader> loaders) {
        this.loaders = new EnumMap<>(DashboardSection.class);
        for (SectionLoader loader : loaders) {
            this.loaders.put(loader.section(), loader);
        }
    }

    /** 全量分区聚合；sectionCode 为 null 时返回四个分区，否则只返回指定分区。 */
    public DashboardView dashboard(String currentStudentId, String requestedStudentId, String sectionCode) {
        validateAccess(currentStudentId, requestedStudentId);
        DashboardSection only = sectionCode == null ? null : DashboardSection.fromCode(sectionCode);

        List<DashboardSectionView> views = new ArrayList<>();
        for (DashboardSection section : DashboardSection.values()) {
            if (only == null || only == section) {
                views.add(load(section, currentStudentId));
            }
        }
        return new DashboardView(currentStudentId, views, OffsetDateTime.now());
    }

    /** 单分区查询与重试（docs/architecture.md §4.8.2）。 */
    public DashboardSectionView section(String currentStudentId, String requestedStudentId, String sectionCode) {
        validateAccess(currentStudentId, requestedStudentId);
        return load(DashboardSection.fromCode(sectionCode), currentStudentId);
    }

    private void validateAccess(String currentStudentId, String requestedStudentId) {
        if (requestedStudentId != null && !requestedStudentId.isBlank()
                && !currentStudentId.equals(requestedStudentId.trim())) {
            throw new BusinessException(ErrorCode.DASHBOARD_FORBIDDEN);
        }
    }

    private DashboardSectionView load(DashboardSection section, String studentId) {
        SectionLoader loader = loaders.get(section);
        if (loader == null) {
            return DashboardSectionView.failed(section);
        }
        try {
            Object data = loader.load(studentId);
            return data == null ? DashboardSectionView.empty(section) : DashboardSectionView.ok(section, data);
        } catch (RuntimeException ex) {
            log.warn("看板分区加载失败 section={} studentId={} type={}",
                    section.code(), studentId, ex.getClass().getName());
            return DashboardSectionView.failed(section);
        }
    }
}
