package com.campus.career.notes;

import java.util.List;
import java.util.Optional;

/**
 * 面经存储端口。
 *
 * <p>落库实现接上后替换内存实现，Service 与 Controller 不改；当前 MVP1 用内存实现跑通契约。
 */
public interface InterviewNoteRepository {

    /** 全部面经；筛选与分页由 Service 完成。 */
    List<InterviewNote> findAll();

    /** 按标识查，供后续点击/探测端点使用。 */
    Optional<InterviewNote> findById(String noteId);

    /** 写入或替换（收录端点与测试造数使用）。 */
    void save(InterviewNote note);
}
