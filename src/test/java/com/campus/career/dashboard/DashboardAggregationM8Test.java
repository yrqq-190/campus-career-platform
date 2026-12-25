package com.campus.career.dashboard;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.campus.career.application.ApplicationRepository;
import com.campus.career.application.ApplicationService;
import com.campus.career.holland.HollandDimension;
import com.campus.career.holland.profile.ProfileRepository;
import com.campus.career.holland.profile.dto.DirectionView;
import com.campus.career.holland.profile.dto.ProfileView;
import com.campus.career.notes.InterviewNoteRepository;
import com.campus.career.notes.InterviewNoteService;
import com.campus.career.notes.dto.PublishInterviewNoteRequest;
import com.campus.career.resume.ConfirmedResume;
import com.campus.career.resume.ConfirmedResumeRepository;
import com.campus.career.resume.ParsedResume;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.web.servlet.MockMvc;

/**
 * T19（Issue #216）契约测试：MVP2-M8-1 四分区状态与隔离、MVP2-M8-2 越权 / 非法分区名 / 写请求拒绝。
 *
 * <p>学生身份统一走 X-Student-Id；每个用例使用独立学生标识隔离内存仓储。
 * 本类会发布一条面经用于验证 reviews 分区，结束后重建上下文以免污染共享内存仓储（与 T17 测试一致）。
 */
@SpringBootTest
@AutoConfigureMockMvc
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class DashboardAggregationM8Test {

    private static final String H = "X-Student-Id";
    private static final String PATH = "/api/v1/dashboard";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ConfirmedResumeRepository resumeRepository;

    @Autowired
    private ProfileRepository profileRepository;

    @Autowired
    private ApplicationRepository applicationRepository;

    @Autowired
    private InterviewNoteRepository noteRepository;

    @Autowired
    private ApplicationService applicationService;

    @Autowired
    private InterviewNoteService noteService;

    @Test
    @DisplayName("MVP2-M8-1：四个分区数据源正常 → 四分区 OK 且带各自数据")
    void allSectionsOkWhenSourcesHaveData() throws Exception {
        String student = "m8-ok-1";
        resumeRepository.replace(student, ConfirmedResume.of(
                new ParsedResume(List.of(), List.of("Java"), List.of(), List.of())));
        profileRepository.replace(student,
                new ProfileView(List.of(new DirectionView("后端开发", "Java 技能")),
                        List.of("上海"), List.of("互联网"), null),
                Map.of(HollandDimension.R, 5));
        applicationService.create(student, "J001", "APPLIED");
        noteService.publish(student, new PublishInterviewNoteRequest(
                "https://example.com/m8-ok-note", "牛客", "示例公司", "后端", "后端开发",
                null, null));

        mockMvc.perform(get(PATH).header(H, student))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("OK"))
                .andExpect(jsonPath("$.data.studentId").value(student))
                .andExpect(jsonPath("$.data.sections.length()").value(4))
                .andExpect(jsonPath("$.data.sections[0].section").value("profile"))
                .andExpect(jsonPath("$.data.sections[0].status").value("OK"))
                .andExpect(jsonPath("$.data.sections[1].section").value("applications"))
                .andExpect(jsonPath("$.data.sections[1].status").value("OK"))
                .andExpect(jsonPath("$.data.sections[2].section").value("interviews"))
                .andExpect(jsonPath("$.data.sections[3].section").value("reviews"))
                .andExpect(jsonPath("$.data.sections[3].status").value("OK"));
    }

    @Test
    @DisplayName("MVP2-M8-1：分区数据源为空 → EMPTY、data = null、HTTP 200")
    void emptySectionsReturnNullData() throws Exception {
        String student = "m8-empty-1";
        mockMvc.perform(get(PATH).header(H, student))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.sections.length()").value(4))
                .andExpect(jsonPath("$.data.sections[0].status").value("EMPTY"))
                .andExpect(jsonPath("$.data.sections[0].data").doesNotExist())
                .andExpect(jsonPath("$.data.sections[1].status").value("EMPTY"))
                .andExpect(jsonPath("$.data.sections[1].data").doesNotExist())
                .andExpect(jsonPath("$.data.sections[2].status").value("EMPTY"))
                .andExpect(jsonPath("$.data.sections[3].status").value("EMPTY"));
    }

    @Test
    @DisplayName("MVP2-M8-2：显式查他人聚合 → 403 DASHBOARD_FORBIDDEN，不返回他人数据")
    void explicitOtherStudentReturns403() throws Exception {
        String other = "m8-other-1";
        applicationService.create(other, "J001", "APPLIED");

        mockMvc.perform(get(PATH).header(H, "m8-self-1").param("studentId", other))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("DASHBOARD_FORBIDDEN"))
                .andExpect(jsonPath("$.data").doesNotExist());
    }

    @Test
    @DisplayName("MVP2-M8-2：分区名非法 → 400 INVALID_ARGUMENT，不查询不写库")
    void invalidSectionReturns400() throws Exception {
        String student = "m8-invalid-1";
        int before = applicationRepository.findByStudent(student).size();

        mockMvc.perform(get(PATH).header(H, student).param("section", "unknown"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_ARGUMENT"));

        mockMvc.perform(get(PATH + "/sections/unknown").header(H, student))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_ARGUMENT"));

        assertThat(applicationRepository.findByStudent(student)).hasSize(before);
    }

    @Test
    @DisplayName("MVP2-M8-2：看板写请求 → 405，不产生数据变更")
    void writeRequestsReturn405() throws Exception {
        String student = "m8-readonly-1";
        assertThat(applicationRepository.findByStudent(student)).isEmpty();

        mockMvc.perform(post(PATH).header(H, student))
                .andExpect(status().isMethodNotAllowed());
        mockMvc.perform(put(PATH).header(H, student))
                .andExpect(status().isMethodNotAllowed());
        mockMvc.perform(patch(PATH).header(H, student))
                .andExpect(status().isMethodNotAllowed());
        mockMvc.perform(delete(PATH).header(H, student))
                .andExpect(status().isMethodNotAllowed());
        mockMvc.perform(post(PATH + "/sections/profile").header(H, student))
                .andExpect(status().isMethodNotAllowed());

        assertThat(applicationRepository.findByStudent(student)).isEmpty();
    }

    @Test
    @DisplayName("MVP2-M8-1：单分区查询仅返回指定分区")
    void singleSectionReturnsOnlyRequestedSection() throws Exception {
        String student = "m8-single-1";
        applicationService.create(student, "J001", "APPLIED");

        mockMvc.perform(get(PATH + "/sections/applications").header(H, student))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.section").value("applications"))
                .andExpect(jsonPath("$.data.status").value("OK"));
    }
}
