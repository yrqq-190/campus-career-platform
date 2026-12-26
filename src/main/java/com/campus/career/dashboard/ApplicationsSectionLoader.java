package com.campus.career.dashboard;

import com.campus.career.application.ApplicationRepository;
import com.campus.career.application.JobApplication;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;

/**
 * 意向清单分区：只读 M4 投递记录，按英文状态编码汇总漏斗与待办（spec/module-08 AC-1、AC-4）。
 */
@Component
public class ApplicationsSectionLoader implements SectionLoader {

    private final ApplicationRepository repository;

    public ApplicationsSectionLoader(ApplicationRepository repository) {
        this.repository = repository;
    }

    @Override
    public DashboardSection section() {
        return DashboardSection.APPLICATIONS;
    }

    @Override
    public Object load(String studentId) {
        List<JobApplication> applications = repository.findByStudent(studentId);
        if (applications.isEmpty()) {
            return null;
        }
        int applied = count(applications, "APPLIED");
        int viewed = count(applications, "VIEWED");
        int interviewing = count(applications, "INTERVIEWING");
        int closed = count(applications, "CLOSED");

        Map<String, Object> funnel = new LinkedHashMap<>();
        funnel.put("applied", applied);
        funnel.put("viewed", viewed);
        funnel.put("interviewing", interviewing);
        funnel.put("closed", closed);

        List<String> highlights = new ArrayList<>();
        int pendingInterview = applied + viewed;
        if (pendingInterview > 0) {
            highlights.add("已投递未约面：" + pendingInterview);
        }
        if (interviewing > 0) {
            highlights.add("约面中：" + interviewing);
        }

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("count", applications.size());
        data.put("funnel", funnel);
        data.put("highlights", highlights);
        return data;
    }

    private static int count(List<JobApplication> applications, String status) {
        return (int) applications.stream().filter(a -> status.equals(a.status())).count();
    }
}
