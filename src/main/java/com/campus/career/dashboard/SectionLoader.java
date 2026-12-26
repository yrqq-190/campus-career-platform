package com.campus.career.dashboard;

/**
 * 单个分区的只读数据源。
 *
 * <p>返回 {@code null} 表示该分区无数据（EMPTY）；抛 {@link RuntimeException}
 * 视为源数据加载失败（FAILED），由 {@link DashboardService} 隔离，不影响其他分区。
 * 只读契约：任何实现都不得写入或修改业务数据（spec/module-08 NFR-3）。
 */
public interface SectionLoader {

    DashboardSection section();

    Object load(String studentId);
}
