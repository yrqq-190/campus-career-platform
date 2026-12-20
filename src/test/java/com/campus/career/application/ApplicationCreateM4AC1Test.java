package com.campus.career.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

/**
 * T14（Issue #210）契约测试，对应 MVP2-M4-1：投递创建成功路径与参数校验。
 *
 * <p>每个用例用独立学生标识，避免共享内存仓储互相干扰；
 * 重复登记与非法流转属 T15（MVP2-M4-2 / M4-3），不在本类覆盖。
 */
@SpringBootTest
@AutoConfigureMockMvc
class ApplicationCreateM4AC1Test {

    private static final String H = "X-Student-Id";
    private static final String PATH = "/api/v1/applications";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ApplicationRepository repository;

    @Test
    @DisplayName("MVP2-M4-1：岗位存在且未登记 → 201，status=APPLIED，返回 applicationId，库中新增 1 条")
    void createReturns201WithAppliedStatus() throws Exception {
        String student = "m4-ac1-create";
        mockMvc.perform(post(PATH)
                        .header(H, student)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"jobId\":\"J001\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.code").value("OK"))
                .andExpect(jsonPath("$.data.applicationId").isNotEmpty())
                .andExpect(jsonPath("$.data.jobId").value("J001"))
                .andExpect(jsonPath("$.data.status").value("APPLIED"))
                .andExpect(jsonPath("$.data.createdAt").exists())
                .andExpect(jsonPath("$.data.updatedAt").exists());

        List<JobApplication> saved = repository.findByStudent(student);
        assertThat(saved).hasSize(1);
        assertThat(saved.get(0).jobId()).isEqualTo("J001");
        assertThat(saved.get(0).status()).isEqualTo("APPLIED");
        assertThat(saved.get(0).jobTitle()).isNotBlank();
    }

    @Test
    @DisplayName("边界：缺 X-Student-Id 头仍 201，身份回落 demo-student")
    void missingStudentHeaderFallsBackToDemoStudent() throws Exception {
        mockMvc.perform(post(PATH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"jobId\":\"J002\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.code").value("OK"))
                .andExpect(jsonPath("$.data.status").value("APPLIED"))
                .andExpect(jsonPath("$.data.jobId").value("J002"));

        assertThat(repository.findByStudent("demo-student"))
                .anyMatch(application -> "J002".equals(application.jobId())
                        && "APPLIED".equals(application.status()));
    }

    @Test
    @DisplayName("异常：jobId 缺失（空 body）→ 400 INVALID_ARGUMENT 不写库")
    void missingBodyReturns400InvalidArgument() throws Exception {
        String student = "m4-ac1-empty";
        mockMvc.perform(post(PATH)
                        .header(H, student)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_ARGUMENT"));

        assertThat(repository.findByStudent(student)).isEmpty();
    }

    @Test
    @DisplayName("异常：jobId 为空白 → 400 INVALID_ARGUMENT 不写库")
    void blankJobIdReturns400InvalidArgument() throws Exception {
        String student = "m4-ac1-blank";
        mockMvc.perform(post(PATH)
                        .header(H, student)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"jobId\":\"   \"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_ARGUMENT"));

        assertThat(repository.findByStudent(student)).isEmpty();
    }

    @Test
    @DisplayName("异常：jobId 无法解析 → 400 INVALID_JOB_ID 不写库（不是 404）")
    void unknownJobIdReturns400InvalidJobId() throws Exception {
        String student = "m4-ac1-unknown";
        mockMvc.perform(post(PATH)
                        .header(H, student)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"jobId\":\"J999\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_JOB_ID"));

        assertThat(repository.findByStudent(student)).isEmpty();
    }

    @Test
    @DisplayName("异常：status 传非法值 → 400 INVALID_ARGUMENT 不写库")
    void invalidStatusValueReturns400InvalidArgument() throws Exception {
        String student = "m4-ac1-status";
        mockMvc.perform(post(PATH)
                        .header(H, student)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"jobId\":\"J001\",\"status\":\"已投递\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_ARGUMENT"));

        assertThat(repository.findByStudent(student)).isEmpty();
    }

    @Test
    @DisplayName("异常：请求体不是合法 JSON → 400 INVALID_ARGUMENT 不写库")
    void malformedJsonReturns400InvalidArgument() throws Exception {
        String student = "m4-ac1-malformed";
        mockMvc.perform(post(PATH)
                        .header(H, student)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_ARGUMENT"));

        assertThat(repository.findByStudent(student)).isEmpty();
    }
}
