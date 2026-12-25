package com.campus.career.reminder;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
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
 * T18a/T18b（Issue #214/#215）契约测试：改期 UPDATE 覆盖、过期置 CANCELLED、取消、409/404。
 */
@SpringBootTest
@AutoConfigureMockMvc
class InterviewRescheduleCancelTest {

    private static final String H = "X-Student-Id";
    private static final String PATH = "/api/v1/interviews";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    @DisplayName("改期到未来：200 RESCHEDULED，5 节点 UPDATE 复位 PENDING，无过期跳过")
    void rescheduleAllFutureNodes() throws Exception {
        String student = "m6-rs-future";
        OffsetDateTime now = OffsetDateTime.now();
        String interviewId = register(student, now.plusDays(10), now.plusDays(10).minusHours(2));

        OffsetDateTime newStart = now.plusDays(20).withNano(0);
        MvcResult result = mockMvc.perform(patch(PATH + "/{id}", interviewId)
                        .header(H, student)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(rescheduleBody(newStart, newStart.minusHours(2))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("RESCHEDULED"))
                .andExpect(jsonPath("$.data.oldRemindersInvalidated").value(true))
                .andExpect(jsonPath("$.data.newReminders.length()").value(5))
                .andExpect(jsonPath("$.data.skippedExpiredNodes.length()").value(0))
                .andReturn();

        JsonNode reminders = getReminders(student, interviewId);
        assertThat(reminders.size()).isEqualTo(5);
        for (int i = 0; i < 5; i++) {
            assertThat(reminders.get(i).path("sendStatus").asText()).isEqualTo("PENDING");
            assertThat(reminders.get(i).path("retryCount").asInt()).isZero();
        }
    }

    @Test
    @DisplayName("改期到较近时间：D3/D1/H2 已过期置 CANCELLED，M30/POST 保留 PENDING，不重插")
    void rescheduleMarksExpiredNodesCancelled() throws Exception {
        String student = "m6-rs-partial";
        OffsetDateTime now = OffsetDateTime.now();
        String interviewId = register(student, now.plusDays(10), now.plusDays(10).minusHours(2));

        OffsetDateTime newStart = now.plusHours(1).withNano(0);
        mockMvc.perform(patch(PATH + "/{id}", interviewId)
                        .header(H, student)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(rescheduleBody(newStart, newStart.minusHours(2))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.newReminders.length()").value(2))
                .andExpect(jsonPath("$.data.skippedExpiredNodes.length()").value(3));

        JsonNode reminders = getReminders(student, interviewId);
        assertThat(statusOf(reminders, "D3")).isEqualTo("CANCELLED");
        assertThat(statusOf(reminders, "D1")).isEqualTo("CANCELLED");
        assertThat(statusOf(reminders, "H2_DEPARTURE")).isEqualTo("CANCELLED");
        assertThat(statusOf(reminders, "M30")).isEqualTo("PENDING");
        assertThat(statusOf(reminders, "POST_REVIEW")).isEqualTo("PENDING");
        // 仍是 5 条同一行，不删除不重插
        assertThat(reminders.size()).isEqualTo(5);
    }

    @Test
    @DisplayName("取消：200 CANCELLED，五节点全置 CANCELLED；再次 PATCH → 409")
    void cancelThenPatchRejected() throws Exception {
        String student = "m6-cancel";
        OffsetDateTime now = OffsetDateTime.now();
        String interviewId = register(student, now.plusDays(10), now.plusDays(10).minusHours(2));

        ObjectNode cancelBody = objectMapper.createObjectNode();
        cancelBody.put("status", "CANCELLED");
        mockMvc.perform(patch(PATH + "/{id}", interviewId)
                        .header(H, student)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(cancelBody)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("CANCELLED"));

        JsonNode reminders = getReminders(student, interviewId);
        for (int i = 0; i < 5; i++) {
            assertThat(reminders.get(i).path("sendStatus").asText()).isEqualTo("CANCELLED");
        }

        // 对已取消面试再次 PATCH → 409，状态不变
        OffsetDateTime another = now.plusDays(30).withNano(0);
        mockMvc.perform(patch(PATH + "/{id}", interviewId)
                        .header(H, student)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(rescheduleBody(another, another.minusHours(2))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("INVALID_STATUS_TRANSITION"));
    }

    @Test
    @DisplayName("interviewId 不存在或非本人 → 404 RESOURCE_NOT_FOUND，不暴露存在性")
    void missingOrForeignInterviewReturns404() throws Exception {
        String student = "m6-owner";
        OffsetDateTime now = OffsetDateTime.now();
        String interviewId = register(student, now.plusDays(10), now.plusDays(10).minusHours(2));

        // 不存在的 id
        ObjectNode body = objectMapper.createObjectNode();
        body.put("status", "CANCELLED");
        mockMvc.perform(patch(PATH + "/{id}", "itv_not_exist")
                        .header(H, student)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));

        // 他人 PATCH 本人资源 → 404
        mockMvc.perform(patch(PATH + "/{id}", interviewId)
                        .header(H, "m6-other-student")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));
    }

    private String register(String student, OffsetDateTime start,
                            OffsetDateTime departure) throws Exception {
        ObjectNode body = objectMapper.createObjectNode();
        body.put("company", "某科技有限公司");
        body.put("position", "后端开发实习生");
        body.put("startTime", start.withNano(0).toString());
        body.put("departureTime", departure.withNano(0).toString());
        body.put("location", "上海市某区某大厦");
        body.put("format", "OFFLINE");
        MvcResult result = mockMvc.perform(post(PATH)
                        .header(H, student)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString())
                .path("data").path("interviewId").asText();
    }

    private String rescheduleBody(OffsetDateTime newStart,
                                  OffsetDateTime newDeparture) throws Exception {
        ObjectNode body = objectMapper.createObjectNode();
        body.put("startTime", newStart.toString());
        body.put("departureTime", newDeparture.toString());
        return objectMapper.writeValueAsString(body);
    }

    private JsonNode getReminders(String student, String interviewId) throws Exception {
        MvcResult result = mockMvc.perform(get(PATH + "/{id}/reminders", interviewId)
                        .header(H, student))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString())
                .path("data").path("reminders");
    }

    private String statusOf(JsonNode reminders, String nodeType) {
        for (int i = 0; i < reminders.size(); i++) {
            if (reminders.get(i).path("nodeType").asText().equals(nodeType)) {
                return reminders.get(i).path("sendStatus").asText();
            }
        }
        throw new AssertionError("节点不存在: " + nodeType);
    }
}