package com.campus.career.notes.dto;

import com.campus.career.notes.InterviewNote;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonPropertyOrder;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.OffsetDateTime;

/**
 * 面经列表 item 视图，字段名与顺序对齐骨架 T11 §2.1 与 MVP2-M7-2。
 *
 * <p>失效外链（{@code linkStatus = INVALID}）额外带 {@code retryUrl}，供前端给同关键词重检兜底；
 * 非失效时不输出该字段。
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
@JsonPropertyOrder({
        "noteId", "url", "source", "company", "position", "direction",
        "linkStatus", "retryUrl", "lastProbedAt", "nextProbeAt", "isDemo"})
public record InterviewNoteView(
        String noteId,
        String url,
        String source,
        String company,
        String position,
        String direction,
        String linkStatus,
        String retryUrl,
        OffsetDateTime lastProbedAt,
        OffsetDateTime nextProbeAt,
        boolean isDemo) {

    /** 同关键词重检入口（M7-2 失效外链兜底）。 */
    static final String RETRY_SEARCH_BASE = "https://www.zhipin.com/web/geek/job?query=";

    public static InterviewNoteView of(InterviewNote note) {
        return new InterviewNoteView(
                note.noteId(),
                note.url(),
                note.source(),
                note.company(),
                note.position(),
                note.direction(),
                note.linkStatus(),
                retryUrl(note),
                note.lastProbedAt(),
                note.nextProbeAt(),
                note.isDemo());
    }

    private static String retryUrl(InterviewNote note) {
        if (!"INVALID".equals(note.linkStatus())) {
            return null;
        }
        String keyword = firstNonBlank(note.position(), note.direction(), note.company(),
                note.source(), note.url());
        return RETRY_SEARCH_BASE + URLEncoder.encode(keyword, StandardCharsets.UTF_8);
    }

    private static String firstNonBlank(String... candidates) {
        for (String candidate : candidates) {
            if (candidate != null && !candidate.isBlank()) {
                return candidate.trim();
            }
        }
        return "";
    }
}
