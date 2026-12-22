package com.campus.career.notes.dto;

import com.campus.career.notes.InterviewNote;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonPropertyOrder;
import java.time.OffsetDateTime;

/**
 * 收录面经外链响应体（201 Created，MVP2-M7-1）。
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
@JsonPropertyOrder({
        "noteId", "url", "source", "company", "position", "direction",
        "linkStatus", "lastProbedAt", "nextProbeAt", "isDemo"})
public record PublishInterviewNoteResponse(
        String noteId,
        String url,
        String source,
        String company,
        String position,
        String direction,
        String linkStatus,
        OffsetDateTime lastProbedAt,
        OffsetDateTime nextProbeAt,
        boolean isDemo) {

    public static PublishInterviewNoteResponse of(InterviewNote note) {
        return new PublishInterviewNoteResponse(
                note.noteId(),
                note.url(),
                note.source(),
                note.company(),
                note.position(),
                note.direction(),
                note.linkStatus(),
                note.lastProbedAt(),
                note.nextProbeAt(),
                note.isDemo());
    }
}
