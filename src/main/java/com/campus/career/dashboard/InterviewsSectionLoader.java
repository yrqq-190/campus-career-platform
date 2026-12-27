package com.campus.career.dashboard;

import com.campus.career.reminder.Interview;
import com.campus.career.reminder.InterviewRepository;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;

/**
 * 面试安排分区：只读 M6 登记的面试，按学生聚合，空则返回 null（EMPTY）。
 *
 * <p>原实现等待 T18b 只读仓储，恒返回 null（EMPTY）；T18b（PR #239）合入后
 * {@link InterviewRepository#findByStudent(String)} 已可用，本类按只读方向接线，
 * 不改 M6 任何写路径与表结构。状态为英文编码（{@code SCHEDULED} / {@code RESCHEDULED} /
 * {@code CANCELLED} / {@code ARCHIVED}），与 M4 投递漏斗、M7 复盘记录口径一致。
 */
@Component
public class InterviewsSectionLoader implements SectionLoader {

    private final InterviewRepository interviewRepository;

    public InterviewsSectionLoader(InterviewRepository interviewRepository) {
        this.interviewRepository = interviewRepository;
    }

    @Override
    public DashboardSection section() {
        return DashboardSection.INTERVIEWS;
    }

    @Override
    public Object load(String studentId) {
        List<Interview> interviews = interviewRepository.findByStudent(studentId);
        if (interviews.isEmpty()) {
            return null;
        }
        List<Map<String, Object>> items = new ArrayList<>();
        for (Interview interview : interviews) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("interviewId", interview.interviewId());
            item.put("company", interview.company());
            item.put("position", interview.position());
            item.put("format", interview.format());
            item.put("location", interview.location());
            item.put("startTime", interview.startTime());
            item.put("departureTime", interview.departureTime());
            item.put("status", interview.status().name());
            items.add(item);
        }
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("count", items.size());
        data.put("items", items);
        return data;
    }
}
