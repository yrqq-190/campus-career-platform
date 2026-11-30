package com.campus.career.notes.dto;

import com.campus.career.notes.InterviewNote;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonPropertyOrder;
import java.time.OffsetDateTime;

/**
 * 面经列表 item 视图，字段名与顺序对齐骨架 T11 §2.1。
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
@JsonPropertyOrder({
        "noteId", "url", "source", "position", "direction",
        "linkStatus", "lastProbedAt", "nextProbeAt", "isDemo"})
public record InterviewNoteView(
        String noteId,
        String url,
        String source,
        String position,
        String direction,
        String linkStatus,
        OffsetDateTime lastProbedAt,
        OffsetDateTime nextProbeAt,
        boolean isDemo) {

    public static InterviewNoteView of(InterviewNote note) {
        return new InterviewNoteView(
                note.noteId(), note.url(), note.source(), note.position(), note.direction(),
                note.linkStatus(), note.lastProbedAt(), note.nextProbeAt(), note.isDemo());
    }
}
