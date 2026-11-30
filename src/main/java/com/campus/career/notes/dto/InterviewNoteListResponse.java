package com.campus.career.notes.dto;

import com.fasterxml.jackson.annotation.JsonPropertyOrder;
import java.util.List;

/**
 * 列表端点 data 视图，对齐骨架 T11 §2.1。
 *
 * @param personalizationApplied 是否具备 M2 画像方向（false 时不做个性化排序，AC-3）
 */
@JsonPropertyOrder({"personalizationApplied", "page", "pageSize", "total", "items"})
public record InterviewNoteListResponse(
        boolean personalizationApplied,
        int page,
        int pageSize,
        int total,
        List<InterviewNoteView> items) {
}
