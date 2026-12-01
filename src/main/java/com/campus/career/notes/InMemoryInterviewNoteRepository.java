package com.campus.career.notes;

import java.time.OffsetDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import org.springframework.stereotype.Repository;

/**
 * 内存实现，预置固定样例作为 AC-1/AC-3 的稳定演示数据。
 *
 * <p>与应用同生命周期；落库实现接上后本类删除。
 */
@Repository
public class InMemoryInterviewNoteRepository implements InterviewNoteRepository {

    private static final OffsetDateTime PROBED = OffsetDateTime.parse("2026-11-12T08:00:00+08:00");
    private static final OffsetDateTime NEXT = OffsetDateTime.parse("2026-11-13T08:00:00+08:00");

    private final ConcurrentMap<String, InterviewNote> notes = new ConcurrentHashMap<>();

    InMemoryInterviewNoteRepository() {
        List.of(
                new InterviewNote("n_001", "https://example.com/notes/1", "某公开招聘社区",
                        "Java 后端开发", "后端开发", "OK", PROBED, NEXT, false),
                new InterviewNote("n_002", "https://example.com/notes/2", "某公开招聘社区",
                        "Java 后端开发", "后端开发", "PENDING", PROBED, NEXT, false),
                new InterviewNote("n_003", "https://example.com/notes/3", "某技术论坛",
                        "前端开发工程师", "前端开发", "OK", PROBED, NEXT, false),
                new InterviewNote("n_004", "https://example.com/notes/4", "某技术论坛",
                        "前端开发工程师", "前端开发", "INVALID", PROBED, NEXT, false),
                new InterviewNote("n_005", "https://example.com/notes/5", "演示数据集",
                        "数据分析师", "数据分析", "OK", PROBED, NEXT, true),
                new InterviewNote("n_006", "https://example.com/notes/6", "某公开招聘社区",
                        "后端开发实习生", "后端开发", "OK", PROBED, NEXT, false))
                .forEach(note -> notes.put(note.noteId(), note));
    }

    @Override
    public List<InterviewNote> findAll() {
        return notes.values().stream()
                .sorted(Comparator.comparing(InterviewNote::noteId))
                .toList();
    }

    @Override
    public Optional<InterviewNote> findById(String noteId) {
        return Optional.ofNullable(notes.get(noteId));
    }

    @Override
    public void save(InterviewNote note) {
        notes.put(note.noteId(), note);
    }
}
