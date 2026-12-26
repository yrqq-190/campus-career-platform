package com.campus.career.dashboard;

import com.campus.career.common.BusinessException;
import com.campus.career.common.ErrorCode;

/**
 * 看板四个固定分区，代码与标题对齐 docs/architecture.md §4.8.1。
 */
public enum DashboardSection {
    PROFILE("profile", "求职画像"),
    APPLICATIONS("applications", "意向清单"),
    INTERVIEWS("interviews", "面试安排"),
    REVIEWS("reviews", "复盘记录");

    private final String code;
    private final String title;

    DashboardSection(String code, String title) {
        this.code = code;
        this.title = title;
    }

    public String code() {
        return code;
    }

    public String title() {
        return title;
    }

    /** 分区名非法 → 400 INVALID_ARGUMENT（spec §五「分区名不合法」，不查询不写库）。 */
    public static DashboardSection fromCode(String code) {
        if (code == null) {
            throw new BusinessException(ErrorCode.INVALID_ARGUMENT, "分区名不能为空");
        }
        for (DashboardSection section : values()) {
            if (section.code.equals(code)) {
                return section;
            }
        }
        throw new BusinessException(ErrorCode.INVALID_ARGUMENT, "分区名不合法：" + code);
    }
}
