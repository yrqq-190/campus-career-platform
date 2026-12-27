package com.campus.career.acceptance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.greaterThanOrEqualTo;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/**
 * T22（Issue #220）验收测试：MVP2-M4-1 ~ M4-4（投递登记与状态流转）。
 *
 * <p>与 T14–T16 的实现侧契约测试互补：本类只通过 HTTP 端点与看板只读视图断言，
 * 不注入仓储或服务；每条 AC 至少覆盖 正常 + 边界/异常，异常流逐行对应
 * {@code spec/mvp2-scope.md} §五。
 */
@SpringBootTest
@AutoConfigureMockMvc
class Mvp2M4AcceptanceTest {

    private static final String H = "X-Student-Id";
    private static final String APPS = "/api/v1/applications";
    private static final String DASHBOARD = "/api/v1/dashboard";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    @DisplayName("MVP2-M4-1 正常：岗位存在且未登记 → 201，status=APPLIED，返回 applicationId；看板意向清单计数 +1")
    void m4Ac1NormalCreateThenDashboardShowsApplied() throws Exception {
        String student = "acc-m4-1-ok";

        mockMvc.perform(post(APPS)
                        .header(H, student)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"jobId\":\"J001\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.code").value("OK"))
                .andExpect(jsonPath("$.data.applicationId").isNotEmpty())
                .andExpect(jsonPath("$.data.jobId").value("J001"))
                .andExpect(jsonPath("$.data.status").value("APPLIED"));

        mockMvc.perform(get(DASHBOARD + "/sections/applications").header(H, student))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("OK"))
                .andExpect(jsonPath("$.data.data.count").value(1))
                .andExpect(jsonPath("$.data.data.funnel.applied").value(1));
    }

    @Test
    @DisplayName("MVP2-M4-1 边界：缺 X-Student-Id 头仍 201，身份回落 demo-student（看板可见）")
    void m4Ac1BoundaryMissingStudentHeaderFallsBackToDemoStudent() throws Exception {
        mockMvc.perform(post(APPS)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"jobId\":\"J003\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.code").value("OK"))
                .andExpect(jsonPath("$.data.status").value("APPLIED"));

        mockMvc.perform(get(DASHBOARD).header(H, "demo-student"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.sections[1].section").value("applications"))
                .andExpect(jsonPath("$.data.sections[1].status").value("OK"))
                .andExpect(jsonPath("$.data.sections[1].data.count", greaterThanOrEqualTo(1)));
    }

    @Test
    @DisplayName("MVP2-M4-1 异常：jobId 缺失 → 400 INVALID_ARGUMENT，看板无数据（不写库）")
    void m4Ac1ExceptionMissingJobIdReturns400AndWritesNothing() throws Exception {
        String student = "acc-m4-1-missing";

        mockMvc.perform(post(APPS)
                        .header(H, student)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"APPLIED\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_ARGUMENT"));

        mockMvc.perform(get(DASHBOARD + "/sections/applications").header(H, student))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("EMPTY"));
    }

    @Test
    @DisplayName("MVP2-M4-1 异常：jobId 无法解析为 job(id) → 400 INVALID_JOB_ID（不是 404），不写库")
    void m4Ac1ExceptionUnknownJobIdReturns400InvalidJobIdAndWritesNothing() throws Exception {
        String student = "acc-m4-1-unknown";

        mockMvc.perform(post(APPS)
                        .header(H, student)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"jobId\":\"J999\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_JOB_ID"));

        mockMvc.perform(get(DASHBOARD + "/sections/applications").header(H, student))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("EMPTY"));
    }

    @Test
    @DisplayName("MVP2-M4-2 异常：同学生重复登记同一岗位 → 409 ALREADY_APPLIED，看板仍只有 1 条")
    void m4Ac2ExceptionDuplicateRegistrationReturns409AndKeepsSingleRow() throws Exception {
        String student = "acc-m4-2-dup";
        String body = "{\"jobId\":\"J002\"}";

        mockMvc.perform(post(APPS).header(H, student)
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated());

        mockMvc.perform(post(APPS).header(H, student)
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("ALREADY_APPLIED"));

        mockMvc.perform(get(DASHBOARD + "/sections/applications").header(H, student))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.data.count").value(1))
                .andExpect(jsonPath("$.data.data.funnel.applied").value(1));
    }

    @Test
    @DisplayName("MVP2-M4-2 边界：不同学生登记同一岗位 → 各自 201，互不拦截")
    void m4Ac2BoundaryDifferentStudentsSameJobBothCreated() throws Exception {
        String first = "acc-m4-2-a";
        String second = "acc-m4-2-b";

        mockMvc.perform(post(APPS).header(H, first)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"jobId\":\"J001\"}"))
                .andExpect(status().isCreated());
        mockMvc.perform(post(APPS).header(H, second)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"jobId\":\"J001\"}"))
                .andExpect(status().isCreated());

        mockMvc.perform(get(DASHBOARD + "/sections/applications").header(H, first))
                .andExpect(jsonPath("$.data.data.count").value(1));
        mockMvc.perform(get(DASHBOARD + "/sections/applications").header(H, second))
                .andExpect(jsonPath("$.data.data.count").value(1));
    }

    @Test
    @DisplayName("MVP2-M4-3 异常：CLOSED 改为 APPLIED → 409 INVALID_STATUS_TRANSITION，状态不变")
    void m4Ac3ExceptionClosedToAppliedReturns409AndStatusUnchanged() throws Exception {
        String student = "acc-m4-3-closed";
        String id = createApplication(student, "J001");

        mockMvc.perform(patch(APPS + "/" + id).header(H, student)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"CLOSED\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("CLOSED"));

        mockMvc.perform(patch(APPS + "/" + id).header(H, student)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"APPLIED\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("INVALID_STATUS_TRANSITION"));

        mockMvc.perform(get(DASHBOARD + "/sections/applications").header(H, student))
                .andExpect(jsonPath("$.data.data.funnel.closed").value(1))
                .andExpect(jsonPath("$.data.data.funnel.applied").value(0));
    }

    @Test
    @DisplayName("MVP2-M4-3 异常：状态值未知 → 400 INVALID_ARGUMENT，状态保持 APPLIED")
    void m4Ac3ExceptionUnknownStatusReturns400AndStatusUnchanged() throws Exception {
        String student = "acc-m4-3-badstatus";
        String id = createApplication(student, "J002");

        mockMvc.perform(patch(APPS + "/" + id).header(H, student)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"已投递\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_ARGUMENT"));

        mockMvc.perform(get(DASHBOARD + "/sections/applications").header(H, student))
                .andExpect(jsonPath("$.data.data.funnel.applied").value(1));
    }

    @Test
    @DisplayName("MVP2-M4-3 异常：路径指名他人 applicationId 或不存在 → 404 RESOURCE_NOT_FOUND，不暴露存在性")
    void m4Ac3ExceptionOtherStudentsOrUnknownApplicationReturns404() throws Exception {
        String owner = "acc-m4-3-owner";
        String intruder = "acc-m4-3-intruder";
        String id = createApplication(owner, "J001");

        mockMvc.perform(patch(APPS + "/" + id).header(H, intruder)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"CLOSED\"}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));

        mockMvc.perform(patch(APPS + "/app_missing_404").header(H, owner)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"CLOSED\"}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));

        mockMvc.perform(get(DASHBOARD + "/sections/applications").header(H, owner))
                .andExpect(jsonPath("$.data.data.funnel.applied").value(1));
    }

    @Test
    @DisplayName("MVP2-M4-4 正常：APPLIED → INTERVIEWING → CLOSED 均 200，updatedAt 每次变化")
    void m4Ac4NormalAppliedToInterviewingToClosedUpdatesUpdatedAt() throws Exception {
        String student = "acc-m4-4-ok";
        String id = createApplication(student, "J001");

        String first = patchStatus(student, id, "INTERVIEWING")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("INTERVIEWING"))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        String updatedAt1 = objectMapper.readTree(first).path("data").path("updatedAt").asText();

        String second = patchStatus(student, id, "CLOSED")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("CLOSED"))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        String updatedAt2 = objectMapper.readTree(second).path("data").path("updatedAt").asText();

        assertThat(updatedAt2)
                .as("每次流转 updatedAt 都必须变化")
                .isNotEqualTo(updatedAt1);

        mockMvc.perform(get(DASHBOARD + "/sections/applications").header(H, student))
                .andExpect(jsonPath("$.data.data.funnel.closed").value(1));
    }

    @Test
    @DisplayName("MVP2-M4-4 边界：APPLIED → VIEWED → INTERVIEWING → CLOSED 全合法链均 200")
    void m4Ac4BoundaryFullLegalChain() throws Exception {
        String student = "acc-m4-4-chain";
        String id = createApplication(student, "J002");

        patchStatus(student, id, "VIEWED")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("VIEWED"));
        patchStatus(student, id, "INTERVIEWING")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("INTERVIEWING"));
        patchStatus(student, id, "CLOSED")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("CLOSED"));

        mockMvc.perform(get(DASHBOARD + "/sections/applications").header(H, student))
                .andExpect(jsonPath("$.data.data.count").value(1))
                .andExpect(jsonPath("$.data.data.funnel.closed").value(1));
    }

    private String createApplication(String student, String jobId) throws Exception {
        String json = mockMvc.perform(post(APPS).header(H, student)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"jobId\":\"" + jobId + "\"}"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        return objectMapper.readTree(json).path("data").path("applicationId").asText();
    }

    private ResultActions patchStatus(
            String student, String id, String status) throws Exception {
        return mockMvc.perform(patch(APPS + "/" + id).header(H, student)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"status\":\"" + status + "\"}"));
    }
}
