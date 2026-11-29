package com.campus.career.mock;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

/**
 * M5 的失败路径：AC-4 的 JD 校验，以及 4.5.2 失败表里的 404。
 *
 * <p>409（会话非 IN_PROGRESS）不在这里：让会话离开 IN_PROGRESS 只有归档一条路，
 * 而归档端点属 AC-3、本 PR 未实现，通过 HTTP 造不出该状态，强行反射改字段等于测实现细节。
 * 409 留到 AC-3 的 PR 里补。
 */
@SpringBootTest
@AutoConfigureMockMvc
class MockInterviewStartAC4Test {

    @Autowired
    MockMvc mockMvc;

    @Test
    @DisplayName("AC-4：JD 不足 50 字返回 400 JD_REQUIRED")
    void rejectTooShortJd() throws Exception {
        mockMvc.perform(post("/api/v1/mock-interviews")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"jdText\":\"太短\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("JD_REQUIRED"));
    }

    @Test
    @DisplayName("AC-4：jdText 缺失返回 400 JD_REQUIRED")
    void rejectMissingJd() throws Exception {
        mockMvc.perform(post("/api/v1/mock-interviews")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("JD_REQUIRED"));
    }

    @Test
    @DisplayName("4.5.2：sessionId 不存在返回 404 NOT_FOUND")
    void rejectUnknownSession() throws Exception {
        mockMvc.perform(post("/api/v1/mock-interviews/{sessionId}/answers", "mi_not_exist")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"questionId\":1,\"answerText\":\"不知道\"}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
    }
}
