package com.campus.career.acceptance;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.web.servlet.MockMvc;

/**
 * T22（Issue #220）验收测试：MVP2-M8-1 ~ M8-2（看板四分区聚合、越权与只读约束）。
 *
 * <p>四个分区用真实上游数据（M4 投递、M7 面经）驱动，状态与数据全部经 HTTP 断言；
 * 分区 FAILED / 隔离由 {@code DashboardServiceSectionIsolationTest} 以桩装载器单测覆盖
 * （正常 HTTP 路径无法让某个只读数据源抛错）。
 */
@SpringBootTest
@AutoConfigureMockMvc
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class Mvp2M8AcceptanceTest {

    private static final String H = "X-Student-Id";
    private static final String PATH = "/api/v1/dashboard";

    @Autowired
    private MockMvc mockMvc;

    @Test
    @DisplayName("MVP2-M8-1 正常：四个分区均无数据 → 四个 EMPTY、data=null、HTTP 200")
    void m8Ac1NormalEmptyStudentGetsEmptySections() throws Exception {
        mockMvc.perform(get(PATH).header(H, "acc-m8-1-empty"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("OK"))
                .andExpect(jsonPath("$.data.studentId").value("acc-m8-1-empty"))
                .andExpect(jsonPath("$.data.sections.length()").value(4))
                .andExpect(jsonPath("$.data.sections[0].section").value("profile"))
                .andExpect(jsonPath("$.data.sections[0].status").value("EMPTY"))
                .andExpect(jsonPath("$.data.sections[1].section").value("applications"))
                .andExpect(jsonPath("$.data.sections[1].status").value("EMPTY"))
                .andExpect(jsonPath("$.data.sections[2].section").value("interviews"))
                .andExpect(jsonPath("$.data.sections[2].status").value("EMPTY"))
                .andExpect(jsonPath("$.data.sections[3].section").value("reviews"))
                .andExpect(jsonPath("$.data.sections[3].status").value("EMPTY"))
                .andExpect(jsonPath("$.data.sections[0].data").doesNotExist())
                .andExpect(jsonPath("$.data.sections[1].data").doesNotExist())
                .andExpect(jsonPath("$.data.sections[2].data").doesNotExist())
                .andExpect(jsonPath("$.data.sections[3].data").doesNotExist());
    }

    @Test
    @DisplayName("MVP2-M8-1 正常：上游有数据的分区为 OK 并带聚合数据，空分区为 EMPTY，互不影响")
    void m8Ac1NormalSectionsReflectM4AndM7Data() throws Exception {
        String student = "acc-m8-1-ok";
        String noteUrl = "https://example.com/notes/acc-m8-1-ok";

        mockMvc.perform(post("/api/v1/applications").header(H, student)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"jobId\":\"J001\"}"))
                .andExpect(status().isCreated());
        mockMvc.perform(post("/api/v1/interview-notes").header(H, student)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"url\":\"" + noteUrl + "\",\"company\":\"验收公司\","
                                + "\"position\":\"验收看板岗位\",\"direction\":\"验收看板方向\","
                                + "\"source\":\"验收看板来源\"}"))
                .andExpect(status().isCreated());

        mockMvc.perform(get(PATH).header(H, student))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.sections[0].status").value("EMPTY"))
                .andExpect(jsonPath("$.data.sections[1].section").value("applications"))
                .andExpect(jsonPath("$.data.sections[1].status").value("OK"))
                .andExpect(jsonPath("$.data.sections[1].data.count").value(1))
                .andExpect(jsonPath("$.data.sections[1].data.funnel.applied").value(1))
                .andExpect(jsonPath("$.data.sections[1].data.funnel.viewed").value(0))
                .andExpect(jsonPath("$.data.sections[1].data.highlights[0]").value("已投递未约面：1"))
                .andExpect(jsonPath("$.data.sections[2].section").value("interviews"))
                .andExpect(jsonPath("$.data.sections[2].status").value("EMPTY"))
                .andExpect(jsonPath("$.data.sections[3].section").value("reviews"))
                .andExpect(jsonPath("$.data.sections[3].status").value("OK"))
                .andExpect(jsonPath("$.data.sections[3].data.count").value(1))
                .andExpect(jsonPath("$.data.sections[3].data.items[0].url").value(noteUrl));
    }

    @Test
    @DisplayName("MVP2-M8-1 边界：单分区查询只返回该分区；无数据分区仍为 EMPTY")
    void m8Ac1BoundarySingleSectionQuery() throws Exception {
        String student = "acc-m8-1-single";
        mockMvc.perform(post("/api/v1/applications").header(H, student)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"jobId\":\"J002\"}"))
                .andExpect(status().isCreated());

        mockMvc.perform(get(PATH + "/sections/applications").header(H, student))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.section").value("applications"))
                .andExpect(jsonPath("$.data.status").value("OK"))
                .andExpect(jsonPath("$.data.data.count").value(1));

        mockMvc.perform(get(PATH + "/sections/reviews").header(H, student))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.section").value("reviews"))
                .andExpect(jsonPath("$.data.status").value("EMPTY"));
    }

    @Test
    @DisplayName("MVP2-M8-2 异常：显式查询他人看板 / 他人分区 → 403 DASHBOARD_FORBIDDEN，不返回他人数据")
    void m8Ac2ExceptionOtherStudentDashboardForbidden() throws Exception {
        String other = "acc-m8-2-other";
        mockMvc.perform(post("/api/v1/applications").header(H, other)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"jobId\":\"J001\"}"))
                .andExpect(status().isCreated());

        mockMvc.perform(get(PATH).header(H, "acc-m8-2-self").param("studentId", other))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("DASHBOARD_FORBIDDEN"))
                .andExpect(jsonPath("$.data").doesNotExist());

        mockMvc.perform(get(PATH + "/sections/applications").header(H, "acc-m8-2-self")
                        .param("studentId", other))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("DASHBOARD_FORBIDDEN"))
                .andExpect(jsonPath("$.data").doesNotExist());
    }

    @Test
    @DisplayName("MVP2-M8-2 边界：显式传本人 studentId → 200，正常返回本人看板")
    void m8Ac2BoundaryExplicitOwnStudentAllowed() throws Exception {
        String student = "acc-m8-2-own";
        mockMvc.perform(get(PATH).header(H, student).param("studentId", student))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.studentId").value(student));
    }

    @Test
    @DisplayName("MVP2-M8-2 异常：分区名非法 → 400 INVALID_ARGUMENT（查询参数与路径两种入口）")
    void m8Ac2ExceptionInvalidSectionReturns400() throws Exception {
        String student = "acc-m8-2-badsection";

        mockMvc.perform(get(PATH).header(H, student).param("section", "unknown"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_ARGUMENT"));

        mockMvc.perform(get(PATH + "/sections/unknown").header(H, student))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_ARGUMENT"));
    }

    @Test
    @DisplayName("MVP2-M8-2 异常：对看板发起写请求 → 405，不产生数据变更")
    void m8Ac2ExceptionWriteRequestsReturn405() throws Exception {
        String student = "acc-m8-2-readonly";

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

        mockMvc.perform(get(PATH + "/sections/applications").header(H, student))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("EMPTY"));
    }
}
