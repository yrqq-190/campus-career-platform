package com.campus.career.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.campus.career.common.BusinessException;
import com.campus.career.common.ErrorCode;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

/**
 * T15（Issue #211）契约测试：MVP2-M4-2 重复登记幂等与 MVP2-M4-3 非法状态流转。
 *
 * <p>越权不另编号，按 spec §五：路径指名他人 applicationId → 404 RESOURCE_NOT_FOUND，
 * 与「记录不存在」同一响应；每个用例使用独立学生标识隔离内存仓储。
 */
@SpringBootTest
@AutoConfigureMockMvc
class ApplicationGuardM4AC2AC3Test {

    private static final String H = "X-Student-Id";
    private static final String PATH = "/api/v1/applications";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private ApplicationRepository repository;

    @Autowired
    private ApplicationService service;

    @Test
    @DisplayName("MVP2-M4-2：同岗位再次登记 → 409 ALREADY_APPLIED，库中仍 1 条")
    void duplicateRegistrationReturns409AlreadyApplied() throws Exception {
        String student = "m4-ac2-dup";
        String applicationId = create(student, "J001");
        assertThat(applicationId).isNotBlank();

        mockMvc.perform(post(PATH)
                        .header(H, student)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"jobId\":\"J001\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("ALREADY_APPLIED"));

        assertThat(repository.findByStudent(student)).hasSize(1);
        assertThat(repository.findByStudentAndJob(student, "J001"))
                .isPresent()
                .get()
                .extracting(JobApplication::status)
                .isEqualTo("APPLIED");
    }

    @Test
    @DisplayName("边界：不同学生登记同一岗位 → 各自 201")
    void differentStudentsCanRegisterSameJob() throws Exception {
        create("m4-ac2-other-a", "J002");

        mockMvc.perform(post(PATH)
                        .header(H, "m4-ac2-other-b")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"jobId\":\"J002\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.status").value("APPLIED"));

        assertThat(repository.findByStudent("m4-ac2-other-a")).hasSize(1);
        assertThat(repository.findByStudent("m4-ac2-other-b")).hasSize(1);
    }

    @Test
    @DisplayName("边界：并发重复登记仅 1 个成功，其余 409 ALREADY_APPLIED，库中仍 1 条")
    void concurrentDuplicateCreatesOnlyOne() throws Exception {
        String student = "m4-ac2-concurrent";
        int threads = 8;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<ErrorCode>> futures = new ArrayList<>();
        try {
            for (int i = 0; i < threads; i++) {
                futures.add(pool.submit(() -> {
                    start.await();
                    try {
                        service.create(student, "J003", null);
                        return null;
                    } catch (BusinessException ex) {
                        return ex.errorCode();
                    }
                }));
            }
            start.countDown();
            int successes = 0;
            int duplicated = 0;
            for (Future<ErrorCode> future : futures) {
                ErrorCode failure = future.get(10, TimeUnit.SECONDS);
                if (failure == null) {
                    successes++;
                } else {
                    assertThat(failure).isEqualTo(ErrorCode.ALREADY_APPLIED);
                    duplicated++;
                }
            }
            assertThat(successes).isEqualTo(1);
            assertThat(duplicated).isEqualTo(threads - 1);
            assertThat(repository.findByStudent(student)).hasSize(1);
        } finally {
            pool.shutdownNow();
        }
    }

    @Test
    @DisplayName("MVP2-M4-3：CLOSED 改为 APPLIED → 409 INVALID_STATUS_TRANSITION，状态不变")
    void closedToAppliedIsRejected() throws Exception {
        String student = "m4-ac3-closed";
        String applicationId = create(student, "J001");

        String firstUpdatedAt = patchStatus(student, applicationId, "INTERVIEWING", 200);
        String closedUpdatedAt = patchStatus(student, applicationId, "CLOSED", 200);
        assertThat(closedUpdatedAt).isNotEqualTo(firstUpdatedAt);

        mockMvc.perform(patch(PATH + "/{id}", applicationId)
                        .header(H, student)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"APPLIED\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("INVALID_STATUS_TRANSITION"));

        assertThat(repository.findById(applicationId))
                .isPresent()
                .get()
                .extracting(JobApplication::status)
                .isEqualTo("CLOSED");
    }

    @Test
    @DisplayName("异常：状态值非法或缺失 → 400 INVALID_ARGUMENT，不写库不改状态")
    void invalidStatusValueIsRejected() throws Exception {
        String student = "m4-ac3-value";
        String applicationId = create(student, "J002");

        mockMvc.perform(patch(PATH + "/{id}", applicationId)
                        .header(H, student)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"已结束\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_ARGUMENT"));

        mockMvc.perform(patch(PATH + "/{id}", applicationId)
                        .header(H, student)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_ARGUMENT"));

        assertThat(repository.findById(applicationId))
                .isPresent()
                .get()
                .extracting(JobApplication::status, JobApplication::version)
                .containsExactly("APPLIED", 0);
    }

    @Test
    @DisplayName("异常：同态与逆向流转 → 409 INVALID_STATUS_TRANSITION，状态不变")
    void sameStateAndReverseTransitionAreRejected() throws Exception {
        String student = "m4-ac3-reverse";
        String applicationId = create(student, "J001");

        mockMvc.perform(patch(PATH + "/{id}", applicationId)
                        .header(H, student)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"APPLIED\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("INVALID_STATUS_TRANSITION"));

        patchStatus(student, applicationId, "VIEWED", 200);

        mockMvc.perform(patch(PATH + "/{id}", applicationId)
                        .header(H, student)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"APPLIED\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("INVALID_STATUS_TRANSITION"));

        assertThat(repository.findById(applicationId))
                .isPresent()
                .get()
                .extracting(JobApplication::status)
                .isEqualTo("VIEWED");
    }

    @Test
    @DisplayName("越权：路径指名他人 applicationId → 404 RESOURCE_NOT_FOUND，不暴露存在性")
    void otherStudentsApplicationReturns404() throws Exception {
        String owner = "m4-ac3-owner";
        String applicationId = create(owner, "J001");

        mockMvc.perform(patch(PATH + "/{id}", applicationId)
                        .header(H, "m4-ac3-intruder")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"VIEWED\"}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));

        assertThat(repository.findById(applicationId))
                .isPresent()
                .get()
                .extracting(JobApplication::status)
                .isEqualTo("APPLIED");
    }

    @Test
    @DisplayName("异常：applicationId 不存在 → 404 RESOURCE_NOT_FOUND")
    void unknownApplicationReturns404() throws Exception {
        mockMvc.perform(patch(PATH + "/{id}", "A999")
                        .header(H, "m4-ac3-missing")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"VIEWED\"}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));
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
                               int expectedStatus) throws Exception {
        MvcResult result = mockMvc.perform(patch(PATH + "/{id}", applicationId)
                        .header(H, student)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"" + target + "\"}"))
                .andExpect(status().is(expectedStatus))
                .andExpect(jsonPath("$.code").value("OK"))
                .andReturn();
        JsonNode body = objectMapper.readTree(result.getResponse().getContentAsString());
        return body.path("data").path("updatedAt").asText();
    }
}
