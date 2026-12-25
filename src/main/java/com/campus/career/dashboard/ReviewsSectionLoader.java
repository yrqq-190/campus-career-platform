package com.campus.career.dashboard;

import com.campus.career.notes.InterviewNote;
import com.campus.career.notes.InterviewNoteRepository;
import com.campus.career.notes.dto.InterviewNoteView;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;

/**
 * 复盘记录分区：只读 M7 面经外链中由该学生收录的条目，空则返回 null（EMPTY）。
 */
@Component
public class ReviewsSectionLoader implements SectionLoader {

    private final InterviewNoteRepository repository;

    public ReviewsSectionLoader(InterviewNoteRepository repository) {
        this.repository = repository;
    }

    @Override
    public DashboardSection section() {
        return DashboardSection.REVIEWS;
    }

    @Override
    public Object load(String studentId) {
        List<InterviewNoteView> items = repository.findAll().stream()
                .filter(note -> studentId.equals(note.studentId()))
                .map(InterviewNoteView::of)
                .toList();
        if (items.isEmpty()) {
            return null;
        }
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("count", items.size());
        data.put("items", items);
        return data;
    }
}
