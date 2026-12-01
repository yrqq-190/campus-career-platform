package com.campus.career.notes;

import com.campus.career.holland.profile.ProfileRepository;
import com.campus.career.notes.dto.InterviewNoteListResponse;
import com.campus.career.notes.dto.InterviewNoteView;
import java.util.Comparator;
import java.util.List;
import org.springframework.stereotype.Service;

/**
 * M7 面经列表业务层：筛选、分页与画像方向降级判定。
 *
 * <p>Controller 只做路由与参数校验；本类不调大模型、不写正文。
 * 画像方向缺失时 personalizationApplied=false，返回默认列表（AC-3）。
 */
@Service
public class InterviewNoteService {

    private final InterviewNoteRepository repository;
    private final ProfileRepository profileRepository;

    public InterviewNoteService(InterviewNoteRepository repository,
                                ProfileRepository profileRepository) {
        this.repository = repository;
        this.profileRepository = profileRepository;
    }

    public InterviewNoteListResponse list(String studentId, String position, String direction,
                                         String source, int page, int pageSize) {
        List<InterviewNote> matched = repository.findAll().stream()
                .sorted(Comparator.comparing(InterviewNote::noteId))
                .filter(note -> matches(note, position, direction, source))
                .toList();

        int total = matched.size();
        int from = (page - 1) * pageSize;
        List<InterviewNoteView> items = from >= total
                ? List.of()
                : matched.subList(from, Math.min(from + pageSize, total)).stream()
                        .map(InterviewNoteView::of)
                        .toList();

        return new InterviewNoteListResponse(personalizationApplied(studentId),
                page, pageSize, total, items);
    }

    private boolean matches(InterviewNote note, String position, String direction, String source) {
        if (notBlank(direction) && !equalsIgnoreCaseNullable(note.direction(), direction)) {
            return false;
        }
        if (notBlank(source) && !equalsNullable(note.source(), source)) {
            return false;
        }
        if (notBlank(position) && !containsIgnoreCaseNullable(note.position(), position)) {
            return false;
        }
        return true;
    }

    private boolean equalsIgnoreCaseNullable(String actual, String expected) {
        return actual != null && actual.equalsIgnoreCase(expected.trim());
    }

    private boolean equalsNullable(String actual, String expected) {
        return actual != null && actual.equals(expected.trim());
    }

    private boolean containsIgnoreCaseNullable(String actual, String expected) {
        return actual != null
                && actual.toLowerCase().contains(expected.trim().toLowerCase());
    }

    private boolean personalizationApplied(String studentId) {
        return profileRepository.find(studentId)
                .map(profile -> profile.directions() != null && !profile.directions().isEmpty())
                .orElse(false);
    }

    private boolean notBlank(String value) {
        return value != null && !value.isBlank();
    }
}
