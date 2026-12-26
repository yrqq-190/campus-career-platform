package com.campus.career.dashboard;

import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * 单个看板分区的响应视图。
 *
 * <p>{@code EMPTY} 与 {@code FAILED} 的 {@code data} 均为 null，区别在
 * {@code FAILED} 额外带 {@code retryable = true}（spec §4.3）。
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record DashboardSectionView(
        String section,
        String title,
        SectionStatus status,
        Object data,
        Boolean retryable) {

    public static DashboardSectionView ok(DashboardSection section, Object data) {
        return new DashboardSectionView(section.code(), section.title(), SectionStatus.OK, data, null);
    }

    public static DashboardSectionView empty(DashboardSection section) {
        return new DashboardSectionView(section.code(), section.title(), SectionStatus.EMPTY, null, null);
    }

    public static DashboardSectionView failed(DashboardSection section) {
        return new DashboardSectionView(section.code(), section.title(), SectionStatus.FAILED, null, true);
    }
}
