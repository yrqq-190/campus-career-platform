package com.campus.career.mock.dto;

import java.time.OffsetDateTime;
import java.util.Map;

/**
 * 归档报告响应，对应 architecture 4.5.3。
 *
 * <p>{@code dimensionScores} 是四维分数，键固定为「专业知识 / 逻辑表达 / 项目经验 / 岗位匹配度」。
 * 某维度一道题都没作答时记 0，并在 {@code summary} 里标注（AC-5 / 边界表「评分维度缺项」）。
 *
 * <p>{@code archivedAt} 用带时区的 OffsetDateTime：契约示例是 {@code +08:00}，
 * 与登记响应的 LocalDateTime 不同——同一份契约里混用两种时间形态是既有约定，不在此处统一。
 */
public record ArchiveReportResponse(
        String sessionId,
        String status,
        int totalScore,
        Map<String, Integer> dimensionScores,
        String summary,
        OffsetDateTime archivedAt) {
}
