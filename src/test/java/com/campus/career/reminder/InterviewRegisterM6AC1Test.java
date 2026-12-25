package com.campus.career.reminder;

import static org.assertj.core.api.Assertions.assertThat;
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
 * T18a（Issue #214）契约测试：MVP2-M6-1 登记面试生成 5 条提醒、基准缺失回退、startTime 非法 400。
 */
@SpringBootTest
@AutoConfigureMockMvc
class InterviewRegisterM6AC1Test {

    private static final String H = "X-Student-Id";
    private static final String PATH = "/api/v1/interviews";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private InterviewRepository interviewRepository;

    @Test
    @DisplayName("MVP2-M6-1：合法登记 → 201，5 条提醒节点与时间正确，baselineFallback=false")
    void registerGeneratesFiveReminders() throws Exception {
        String student = "m6-ac1-five";
        OffsetDateTime start = OffsetDateTime.now().plusDays(10).withNano(0);
        OffsetDateTime departure = start.minusHours(2);

        MvcResult result = mockMvc.perform(post(PATH)
                        .header(H, student)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody(start, departure, false)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.code").value("OK"))
                .andExpect(jsonPath("$.data.interviewId").isNotEmpty())
                .andExpect(jsonPath("$.data.status").value("SCHEDULED"))
                .andExpect(jsonPath("$.data.baselineFallback").value(false))
                .andExpect(jsonPath("$.data.reminders.length()").value(5))
                .andReturn();

        JsonNode reminders = objectMapper
                .readTree(result.getResponse().getContentAsString())
                .path("data").path("reminders");
        assertNode(reminders, 0, "D3", start.minusDays(3));
        assertNode(reminders, 1, "D1", start.minusDays(1));
        assertNode(reminders, 2, "H2_DEPARTURE", departure.minusHours(2));
        assertNode(reminders, 3, "M30", start.minusMinutes(30));
        assertNode(reminders, 4, "POST_REVIEW", start.plusHours(2));
    }

    @Test
    @DisplayName("MVP2-M6-1：departureTime 缺失 → baselineFallback=true，H2 按 startTime-2h")
    void baselineFallbackWhenDepartureMissing() throws Exception {
        String student = "m6-ac1-fallback";
        OffsetDateTime start = OffsetDateTime.now().plusDays(8).withNano(0);

        MvcResult result = mockMvc.perform(post(PATH)
                        .header(H, student)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody(start, null, false)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.baselineFallback").value(true))
                .andReturn();

        JsonNode reminders = objectMapper
                .readTree(result.getResponse().getContentAsString())
                .path("data").path("reminders");
        assertNode(reminders, 2, "H2_DEPARTURE", start.minusHours(2));
    }

    @Test
    @DisplayName("异常：startTime 早于当前 → 400 INVALID_ARGUMENT，不写库")
    void pastStartTimeReturns400() throws Exception {
        String student = "m6-ac1-past";
        OffsetDateTime start = OffsetDateTime.now().minusDays(1).withNano(0);

        mockMvc.perform(post(PATH)
                        .header(H, student)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody(start, start.minusHours(2), false)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_ARGUMENT"));

        assertThat(interviewRepository.findByStudent(student)).isEmpty();
    }

    private String requestBody(OffsetDateTime start, OffsetDateTime departure,
                               boolean cancelled) throws Exception {
        ObjectNode node = objectMapper.createObjectNode();
        node.put("company", "某科技有限公司");
        node.put("position", "后端开发实习生");
        node.put("startTime", start.toString());
        if (departure != null) {
            node.put("departureTime", departure.toString());
        }
        node.put("location", "上海市某区某大厦");
        node.put("format", "OFFLINE");
        return objectMapper.writeValueAsString(node);
    }

    private void assertNode(JsonNode reminders, int index, String expectedNode,
                            OffsetDateTime expectedTime) {
        JsonNode item = reminders.get(index);
        assertThat(item.path("nodeType").asText()).isEqualTo(expectedNode);
        assertThat(OffsetDateTime.parse(item.path("triggerAt").asText()))
                .isEqualTo(expectedTime.withNano(0));
    }
}