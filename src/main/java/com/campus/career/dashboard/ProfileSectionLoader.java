package com.campus.career.dashboard;

import com.campus.career.holland.profile.ProfileRepository;
import com.campus.career.holland.profile.dto.ProfileView;
import com.campus.career.resume.ConfirmedResume;
import com.campus.career.resume.ConfirmedResumeRepository;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import org.springframework.stereotype.Component;

/**
 * 求职画像分区：只读 M1 已确认档案与 M2 当前画像，两者都无数据时返回 null（EMPTY）。
 */
@Component
public class ProfileSectionLoader implements SectionLoader {

    private final ConfirmedResumeRepository resumeRepository;
    private final ProfileRepository profileRepository;

    public ProfileSectionLoader(ConfirmedResumeRepository resumeRepository,
                                ProfileRepository profileRepository) {
        this.resumeRepository = resumeRepository;
        this.profileRepository = profileRepository;
    }

    @Override
    public DashboardSection section() {
        return DashboardSection.PROFILE;
    }

    @Override
    public Object load(String studentId) {
        Optional<ConfirmedResume> resume = resumeRepository.find(studentId);
        Optional<ProfileView> profile = profileRepository.find(studentId);
        if (resume.isEmpty() && profile.isEmpty()) {
            return null;
        }
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("resumeStatus", resume.map(ConfirmedResume::status).orElse(null));
        data.put("confirmedAt", resume.map(ConfirmedResume::confirmedAt).orElse(null));
        data.put("profile", profile.orElse(null));
        return data;
    }
}
