package com.campus.career.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.OffsetDateTime;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

/**
 * T16（Issue #212）契约测试：MVP2-M4-4 合法状态链与 jobId 无法解析 400。
 *
 * <p>依据：{@code spec/mvp2-scope.md} §4.1 允许迁移表、§五异常流、MVP2-M4-4；
 * {@code plans/mvp2-plan.md} T16 行。自动过期不在 spec 定义内，
 * 且 {@code docs/review/mvp2-task-boundaries.md} 边界 3 明确禁止「用自动过期代替显式流转」。
 */
@SpringBootTest
@AutoConfigureMockMvc
class ApplicationStatusFlowM4AC4Test {

    private static final String H = "X-Student-Id";
    private static final String PATH = "/api/v1/applications";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private ApplicationRepository repository;

    @Test
    @DisplayName("MVP2-M4-4：APPLIED→INTERVIEWING→CLOSED 均 200，updatedAt 每次变化")
    void legalChainAppliedToInterviewingToClosed() throws Exception {
        String student = "m4-ac4-chain";
        String applicationId = create(student, "J001");
        OffsetDateTime appliedUpdatedAt = repository.findById(applicationId).orElseThrow().updatedAt();

        String firstUpdatedAt = patchStatus(student, applicationId, "INTERVIEWING", "INTERVIEWING");
        assertThat(OffsetDateTime.parse(firstUpdatedAt)).isAfter(appliedUpdatedAt);

        String closedUpdatedAt = patchStatus(student, applicationId, "CLOSED", "CLOSED");
        assertThat(OffsetDateTime.parse(closedUpdatedAt)).isAfter(OffsetDateTime.parse(firstUpdatedAt));

        assertThat(repository.findById(applicationId))
                .isPresent()
                .get()
                .extracting(JobApplication::status)
                .isEqualTo("CLOSED");
    }

    @Test
    @DisplayName("边界：APPLIED→VIEWED→INTERVIEWING→CLOSED 全合法链均 200 且 updatedAt 递增")
    void fullLegalChainWithViewed() throws Exception {
        String student = "m4-ac4-viewed";
        String applicationId = create(student, "J002");
        OffsetDateTime previous = repository.findById(applicationId).orElseThrow().updatedAt();

        for (String target : new String[] {"VIEWED", "INTERVIEWING", "CLOSED"}) {
            String updatedAt = patchStatus(student, applicationId, target, target);
            assertThat(OffsetDateTime.parse(updatedAt)).isAfter(previous);
            previous = OffsetDateTime.parse(updatedAt);
        }
        assertThat(repository.findById(applicationId))
                .isPresent()
                .get()
                .extracting(JobApplication::status)
                .isEqualTo("CLOSED");
    }

    @Test
    @DisplayName("异常：jobId 无法解析 → 400 INVALID_JOB_ID（非 404），不写库")
    void unresolvedJobIdReturns400InvalidJobId() throws Exception {
        String student = "m4-ac4-bad-job";
        mockMvc.perform(post(PATH)
                        .header(H, student)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"jobId\":\"J009\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_JOB_ID"));

        assertThat(repository.findByStudent(student)).isEmpty();
    }

    private String create(String student, String jobId) throws Exception {
        MvcResult result = mockMvc.perform(post(PATH)
                        .header(H, student)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"jobId\":\"" + jobId + "\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        JsonNode body = objectMapper.readTree(result.getResponse().getContentAsString());
        return body.path("data").path("applicationId").asText();
    }

    private String patchStatus(String student, String applicationId, String target,
                               String expectedStatus) throws Exception {
        MvcResult result = mockMvc.perform(patch(PATH + "/{id}", applicationId)
                        .header(H, student)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"" + target + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("OK"))
                .andExpect(jsonPath("$.data.status").value(expectedStatus))
                .andReturn();
        JsonNode body = objectMapper.readTree(result.getResponse().getContentAsString());
        return body.path("data").path("updatedAt").asText();
    }
}
