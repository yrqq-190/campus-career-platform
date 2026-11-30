package com.campus.career.mock.dto;

import java.util.List;

/**
 * 未答完就归档的 409 响应体（4.5.3 失败表第一行：返回未答题目列表）。
 *
 * <p>形状对齐 M2 的 {@code QuizIncompleteResponse}：在 {@code {code, message, requestId}} 之外
 * 多一个 {@code missing} 数组，而不是把题号塞进 message 文本——前端要靠它定位到具体题目。
 */
public record MockReportIncompleteResponse(
        String code,
        String message,
        String requestId,
        List<Integer> missing) {
}
