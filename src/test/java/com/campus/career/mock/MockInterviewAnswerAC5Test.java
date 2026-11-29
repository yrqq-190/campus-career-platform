package com.campus.career.mock;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.greaterThan;
import static org.hamcrest.Matchers.greaterThanOrEqualTo;
import static org.hamcrest.Matchers.lessThan;
import static org.hamcrest.Matchers.lessThanOrEqualTo;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest
@AutoConfigureMockMvc
class MockInterviewAnswerAC5Test {

    @Autowired
    MockMvc mockMvc;
    @Autowired
    ObjectMapper objectMapper;

    @Test
    @DisplayName("AC-5：极短且零命中，scoreStatus=PARTIAL 且给出缺项提示")
    void submitTooShortAnswer() throws Exception {
        String sessionId = createSession();
        mockMvc.perform(post("/api/v1/mock-interviews/{sessionId}/answers", sessionId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"questionId\":1,\"answerText\":\"不知道\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.scoreStatus").value("PARTIAL"))
                .andExpect(jsonPath("$.data.score", greaterThanOrEqualTo(0)))
                .andExpect(jsonPath("$.data.score", lessThanOrEqualTo(100)))
                .andExpect(jsonPath("$.data.feedback").isNotEmpty());
    }

    /**
     * AC-5 的补充覆盖：<b>有命中但很短</b>，走 tooShort 分支出低分，而不是零命中分支。
     *
     * <p>首题是题库第一条（维度「项目经验」），「线上故障」4 字命中「故障」一个词：
     * 不会被零命中规则判 0，也不会因为字数够而判 COMPLETE。
     * 按公式 100 × (0.7 × 1/3 + 0.3 × 4/50) ≈ 26 分。
     */
    @Test
    @DisplayName("AC-5 补充：有命中但很短，低分 + PARTIAL + 展开提示")
    void submitShortButRelevantAnswer() throws Exception {
        String sessionId = createSession();
        mockMvc.perform(post("/api/v1/mock-interviews/{sessionId}/answers", sessionId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"questionId\":1,\"answerText\":\"线上故障\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.scoreStatus").value("PARTIAL"))
                .andExpect(jsonPath("$.data.score", greaterThan(0)))
                .andExpect(jsonPath("$.data.score", lessThan(100)))
                .andExpect(jsonPath("$.data.feedback", containsString("过于简短")));
    }

    private String createSession() throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/mock-interviews")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"jdText\":\"负责后端服务开发，熟悉 Java、Spring Boot、MySQL，参与高并发系统的设计与优化，要求三年以上经验，能独立排查线上问题。\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        JsonNode node = objectMapper.readTree(result.getResponse().getContentAsString());
        return node.path("data").path("sessionId").asText();
    }
}
