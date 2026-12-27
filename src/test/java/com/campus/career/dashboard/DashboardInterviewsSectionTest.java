package com.campus.career.dashboard;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.charset.StandardCharsets;
import java.time.OffsetDateTime;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

/**
 * MVP2-M8-1 面试安排分区接线测试：T18b（PR #239）合入后，interviews 分区按学生只读
 * M6 登记的面试，无数据仍为 EMPTY，有数据为 OK 并带条目；他生数据不可见。
 */
@SpringBootTest
@AutoConfigureMockMvc
class DashboardInterviewsSectionTest {

    private static final String H = "X-Student-Id";
    private static final String DASHBOARD = "/api/v1/dashboard";
    private static final String INTERVIEWS = "/api/v1/interviews";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    @DisplayName("MVP2-M8-1：无面试登记 → interviews 分区 EMPTY、data=null")
    void emptyWhenNoInterview() throws Exception {
        mockMvc.perform(get(DASHBOARD + "/sections/interviews").header(H, "m8-itv-empty"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.section").value("interviews"))
                .andExpect(jsonPath("$.data.status").value("EMPTY"))
                .andExpect(jsonPath("$.data.data").doesNotExist());
    }

    @Test
    @DisplayName("MVP2-M8-1：已登记面试 → interviews 分区 OK，返回 count 与条目（含状态英文编码）")
    void okWithRegisteredInterview() throws Exception {
        String student = "m8-itv-ok";
        OffsetDateTime start = OffsetDateTime.now().plusDays(5).withNano(0);
        String interviewId = register(student, start);

        mockMvc.perform(get(DASHBOARD).header(H, student))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.sections[2].section").value("interviews"))
                .andExpect(jsonPath("$.data.sections[2].status").value("OK"))
                .andExpect(jsonPath("$.data.sections[2].data.count").value(1))
                .andExpect(jsonPath("$.data.sections[2].data.items[0].interviewId").value(interviewId))
                .andExpect(jsonPath("$.data.sections[2].data.items[0].company").value("看板验收公司"))
                .andExpect(jsonPath("$.data.sections[2].data.items[0].position").value("后端开发实习生"))
                .andExpect(jsonPath("$.data.sections[2].data.items[0].status").value("SCHEDULED"))
                .andExpect(jsonPath("$.data.sections[2].data.items[0].startTime").exists());

        mockMvc.perform(get(DASHBOARD + "/sections/interviews").header(H, student))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("OK"))
                .andExpect(jsonPath("$.data.data.count").value(1));
    }

    @Test
    @DisplayName("MVP2-M8-1：取消后分区仍为 OK，条目状态为 CANCELLED")
    void cancelledInterviewReflectedInSection() throws Exception {
        String student = "m8-itv-cancel";
        OffsetDateTime start = OffsetDateTime.now().plusDays(6).withNano(0);
        String interviewId = register(student, start);

        mockMvc.perform(patch(INTERVIEWS + "/" + interviewId).header(H, student)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"CANCELLED\"}"))
                .andExpect(status().isOk());

        mockMvc.perform(get(DASHBOARD + "/sections/interviews").header(H, student))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("OK"))
                .andExpect(jsonPath("$.data.data.items[0].status").value("CANCELLED"));
    }

    @Test
    @DisplayName("MVP2-M8-1：另一学生不看到他人的面试（分区按学生隔离）")
    void otherStudentDoesNotSeeInterview() throws Exception {
        register("m8-itv-owner", OffsetDateTime.now().plusDays(7).withNano(0));

        mockMvc.perform(get(DASHBOARD + "/sections/interviews").header(H, "m8-itv-other"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("EMPTY"));
    }

    private String register(String student, OffsetDateTime start) throws Exception {
        String body = "{\"company\":\"看板验收公司\",\"position\":\"后端开发实习生\","
                + "\"startTime\":\"" + start + "\",\"location\":\"上海市\",\"format\":\"OFFLINE\"}";
        String json = mockMvc.perform(post(INTERVIEWS).header(H, student)
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        return objectMapper.readTree(json).path("data").path("interviewId").asText();
    }
}
