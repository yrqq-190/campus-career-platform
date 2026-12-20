package com.campus.career.notes.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/**
 * 收录面经外链请求体（MVP2-M7-1 / M7-3）。
 *
 * <p>只收外链与元信息（公司 / 岗位 / 方向等），不含面经正文（NFR-4）。
 * 显式声明 {@code content} / {@code body} 只为识别并拒绝携带正文的请求（400 INVALID_ARGUMENT），
 * 两字段不落库、不进入领域模型。
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record PublishInterviewNoteRequest(
        String url,
        String source,
        String company,
        String position,
        String direction,
        String content,
        String body) {
}
