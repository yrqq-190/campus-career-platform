package com.campus.career.notes;

import java.util.List;
import java.util.Optional;

/**
 * 面经存储端口。
 *
 * <p>落库实现接上后替换内存实现，Service 与 Controller 不改；当前用内存实现跑通契约。
 */
public interface InterviewNoteRepository {

    /** 全部面经；筛选与分页由 Service 完成。 */
    List<InterviewNote> findAll();

    /** 按标识查，供后续点击/探测端点使用。 */
    Optional<InterviewNote> findById(String noteId);

    /** 写入或替换（收录端点与测试造数使用）。 */
    void save(InterviewNote note);

    /**
     * 同一学生是否已发布过同一链接。
     *
     * <p>对应 T13 的唯一键 {@code uk_note_student_url(student_id, source_url)}；
     * 应用层先查后插作为兜底（{@code student_id} 为空时数据库唯一键不阻拦多个 NULL）。
     */
    default boolean existsByStudentAndSourceUrl(String studentId, String sourceUrl) {
        if (studentId == null || sourceUrl == null) {
            return false;
        }
        return findAll().stream()
                .anyMatch(note -> studentId.equals(note.studentId())
                        && sourceUrl.equals(note.url()));
    }
}
