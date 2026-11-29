package com.campus.career.mock;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

/**
 * M5 端点 3：生成并归档最终报告（AC-3），外加 4.5.2 遗留的 409。
 *
 * <p>409 此前在 #156 里是缺口：让会话离开 IN_PROGRESS 只有归档一条路，
 * 而归档端点当时没实现，HTTP 造不出该状态，只能反射改字段（等于测实现细节）。
 * 本类先归档、再作答，用真实请求把 409 补上。
 */
@SpringBootTest
@AutoConfigureMockMvc
class MockInterviewReportAC3Test {

    private static final String JD =
            "负责后端接口开发与线上故障处理，要求熟悉 Java、Spring Boot、MySQL 与缓存设计，"
                    + "具备日志排查与容量评估能力。";

    private static final String GOOD_ANSWER =
            "我先看监控和日志定位报错接口，确认是超时还是异常，然后评估影响范围；"
                    + "如果是容量问题就扩容，如果是代码问题就回滚最近一次发布，最后补监控和复盘。";

    @Autowired
    MockMvc mockMvc;

    @Test
    @DisplayName("AC-3：答完 5 题后归档，返回四维分数与评价")
    void archiveAfterAllAnswered() throws Exception {
        String student = "stu_ac3_full";
        String sessionId = start(student);
        answerAll(student, sessionId);

        mockMvc.perform(post("/api/v1/mock-interviews/{sessionId}/report", sessionId)
                        .header("X-Student-Id", student))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.code").value("OK"))
                .andExpect(jsonPath("$.data.sessionId").value(sessionId))
                .andExpect(jsonPath("$.data.status").value("ARCHIVED"))
                .andExpect(jsonPath("$.data.totalScore").isNumber())
                .andExpect(jsonPath("$.data.dimensionScores.专业知识").isNumber())
                .andExpect(jsonPath("$.data.dimensionScores.逻辑表达").isNumber())
                .andExpect(jsonPath("$.data.dimensionScores.项目经验").isNumber())
                .andExpect(jsonPath("$.data.dimensionScores.岗位匹配度").isNumber())
                .andExpect(jsonPath("$.data.summary").isNotEmpty())
                .andExpect(jsonPath("$.data.archivedAt").isNotEmpty());
    }

    @Test
    @DisplayName("AC-3：未答完就归档返回 409，并给出未答题目列表")
    void rejectArchiveWhenIncomplete() throws Exception {
        String student = "stu_ac3_partial";
        String sessionId = start(student);
        answerOne(student, sessionId, 1);

        mockMvc.perform(post("/api/v1/mock-interviews/{sessionId}/report", sessionId)
                        .header("X-Student-Id", student))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CONFLICT"))
                .andExpect(jsonPath("$.missing").isArray())
                .andExpect(jsonPath("$.missing.length()").value(4));
    }

    @Test
    @DisplayName("AC-3：重复归档返回同一份报告，不产生第二份（幂等）")
    void archiveIsIdempotent() throws Exception {
        String student = "stu_ac3_idem";
        String sessionId = start(student);
        answerAll(student, sessionId);

        String first = archive(student, sessionId);
        String second = archive(student, sessionId);

        // JsonPath.read 是泛型方法，直接内联会与 assertThat 的重载冲突，先落到 Object 再断言
        Object firstScore = JsonPath.read(first, "$.data.totalScore");
        Object secondScore = JsonPath.read(second, "$.data.totalScore");
        Object secondStatus = JsonPath.read(second, "$.data.status");

        assertThat(secondScore).isEqualTo(firstScore);
        assertThat(secondStatus).isEqualTo("ARCHIVED");
    }

    @Test
    @DisplayName("4.5.2：会话已归档后再作答返回 409（#156 遗留用例）")
    void rejectAnswerAfterArchived() throws Exception {
        String student = "stu_ac3_409";
        String sessionId = start(student);
        answerAll(student, sessionId);
        archive(student, sessionId);

        mockMvc.perform(post("/api/v1/mock-interviews/{sessionId}/answers", sessionId)
                        .header("X-Student-Id", student)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"questionId\":1,\"answerText\":\"" + GOOD_ANSWER + "\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CONFLICT"));
    }

    @Test
    @DisplayName("4.5.3：会话不存在返回 404")
    void rejectUnknownSession() throws Exception {
        mockMvc.perform(post("/api/v1/mock-interviews/{sessionId}/report", "mi_not_exist")
                        .header("X-Student-Id", "stu_ac3_404"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
    }

    // ---------- 辅助 ----------

    private String start(String student) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/mock-interviews")
                        .header("X-Student-Id", student)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"jdText\":\"" + JD + "\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        return JsonPath.read(result.getResponse().getContentAsString(), "$.data.sessionId");
    }

    private void answerOne(String student, String sessionId, int questionId) throws Exception {
        mockMvc.perform(post("/api/v1/mock-interviews/{sessionId}/answers", sessionId)
                        .header("X-Student-Id", student)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"questionId\":" + questionId + ",\"answerText\":\""
                                + GOOD_ANSWER + "\"}"))
                .andExpect(status().isOk());
    }

    /** 顺着 nextQuestion 把 5 题答完，不写死题号，避免题库调整后用例失效。 */
    private void answerAll(String student, String sessionId) throws Exception {
        int questionId = 1;
        while (true) {
            MvcResult result = mockMvc.perform(post("/api/v1/mock-interviews/{sessionId}/answers", sessionId)
                            .header("X-Student-Id", student)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"questionId\":" + questionId + ",\"answerText\":\""
                                    + GOOD_ANSWER + "\"}"))
                    .andExpect(status().isOk())
                    .andReturn();
            String body = result.getResponse().getContentAsString();
            if (!(Boolean) JsonPath.read(body, "$.data.hasNextQuestion")) {
                return;
            }
            questionId = JsonPath.read(body, "$.data.nextQuestion.questionId");
        }
    }

    private String archive(String student, String sessionId) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/mock-interviews/{sessionId}/report", sessionId)
                        .header("X-Student-Id", student))
                .andExpect(status().isCreated())
                .andReturn();
        return result.getResponse().getContentAsString();
    }
}
