package com.campus.career.dashboard;

import java.time.OffsetDateTime;
import java.util.List;

/**
 * 看板全量聚合响应，字段对齐 docs/architecture.md §4.8.1。
 */
public record DashboardView(
        String studentId,
        List<DashboardSectionView> sections,
        OffsetDateTime renderedAt) {
}
