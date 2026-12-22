package com.campus.career.notes;

import com.campus.career.common.BusinessException;
import com.campus.career.common.ErrorCode;
import com.campus.career.holland.profile.ProfileRepository;
import com.campus.career.notes.dto.InterviewNoteListResponse;
import com.campus.career.notes.dto.InterviewNoteView;
import com.campus.career.notes.dto.PublishInterviewNoteRequest;
import com.campus.career.notes.dto.PublishInterviewNoteResponse;
import java.net.URI;
import java.net.URISyntaxException;
import java.time.OffsetDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import org.springframework.stereotype.Service;

/**
 * M7 面经外链业务层：列表筛选 / 分页、画像方向降级判定，以及 MVP2 的外链发布。
 *
 * <p>Controller 只做路由与参数绑定；本类不调大模型、不写正文（NFR-4）。
 * 画像方向缺失时 personalizationApplied=false，返回默认列表（AC-3）。
 */
@Service
public class InterviewNoteService {

    /** 与 {@code interview_note.source_url VARCHAR(512)} 对齐，超长在应用层拦下转 400。 */
    static final int MAX_URL_LENGTH = 512;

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

    /**
     * 发布面经外链（MVP2-M7-1 / M7-3）。
     *
     * <p>同步方法 + 先查后插，保证同一 JVM 内并发发布同学生同链接也只会成功一条；
     * 落库后由唯一键 {@code uk_note_student_url(student_id, source_url)} 兜底。
     * 跨学生发布同一链接互不拦截（旧全表唯一键已按 T13 删除）。
     *
     * @throws BusinessException url 缺失/非法、携带正文 → 400 INVALID_ARGUMENT；
     *                           同学生重复同一链接 → 409 DUPLICATE_RESOURCE
     */
    public synchronized PublishInterviewNoteResponse publish(String studentId,
                                                             PublishInterviewNoteRequest request) {
        if (request == null || request.url() == null || request.url().isBlank()) {
            throw new BusinessException(ErrorCode.INVALID_ARGUMENT, "url 不能为空");
        }
        if (request.content() != null || request.body() != null) {
            throw new BusinessException(ErrorCode.INVALID_ARGUMENT,
                    "面经发布仅接受外链与元信息，不接受正文");
        }
        String url = request.url().trim();
        if (url.length() > MAX_URL_LENGTH || !isValidHttpUrl(url)) {
            throw new BusinessException(ErrorCode.INVALID_ARGUMENT,
                    "url 必须是合法的 http/https 链接");
        }
        if (repository.existsByStudentAndSourceUrl(studentId, url)) {
            throw new BusinessException(ErrorCode.DUPLICATE_RESOURCE, "已发布过该链接");
        }

        OffsetDateTime now = OffsetDateTime.now();
        InterviewNote note = new InterviewNote(
                nextNoteId(),
                studentId,
                url,
                trimToNull(request.source()),
                trimToNull(request.company()),
                trimToNull(request.position()),
                trimToNull(request.direction()),
                "PENDING",
                null,
                now.plusHours(24),
                false);
        repository.save(note);
        return PublishInterviewNoteResponse.of(note);
    }

    private String nextNoteId() {
        int max = 0;
        for (InterviewNote note : repository.findAll()) {
            String id = note.noteId();
            if (id != null && id.startsWith("n_")) {
                try {
                    max = Math.max(max, Integer.parseInt(id.substring(2)));
                } catch (NumberFormatException ignored) {
                    // 非 n_<数字> 形式的存量标识不参与序号推导
                }
            }
        }
        int next = max + 1;
        String candidate = String.format("n_%03d", next);
        while (repository.findById(candidate).isPresent()) {
            next++;
            candidate = String.format("n_%03d", next);
        }
        return candidate;
    }

    private boolean isValidHttpUrl(String value) {
        try {
            URI uri = new URI(value);
            String scheme = uri.getScheme();
            if (scheme == null) {
                return false;
            }
            String normalized = scheme.toLowerCase(Locale.ROOT);
            if (!"http".equals(normalized) && !"https".equals(normalized)) {
                return false;
            }
            return uri.getHost() != null && !uri.getHost().isBlank();
        } catch (URISyntaxException ex) {
            return false;
        }
    }

    private String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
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
