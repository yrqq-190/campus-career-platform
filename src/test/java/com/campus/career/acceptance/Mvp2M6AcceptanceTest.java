package com.campus.career.acceptance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.campus.career.reminder.ReminderScanService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.nio.charset.StandardCharsets;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

/**
 * T22（Issue #220）验收测试：MVP2-M6-1 ~ M6-3（面试登记、改期取消、提醒扫描与幂等）。
 *
 * <p>状态一律用 HTTP 响应与 {@code GET /interviews/{id}/reminders} 断言；只有到期扫描
 * 没有对外端点，故注入 {@link ReminderScanService} 触发（与 {@code @Scheduled} 同一入口）。
 * 调度间隔调大，避免后台定时任务在用例中途抢跑。
 */
@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = "career.reminder.scan-delay-ms=3600000")
class Mvp2M6AcceptanceTest {

    private static final String H = "X-Student-Id";
    private static final String PATH = "/api/v1/interviews";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private ReminderScanService scanService;

    @Test
    @DisplayName("MVP2-M6-1 正常：登记面试 → 201，生成 5 条 PENDING 提醒（D3/D1/H2_DEPARTURE/M30/POST_REVIEW）")
    void m6Ac1NormalRegisterCreatesFivePendingReminders() throws Exception {
        String student = "acc-m6-1-ok";
        OffsetDateTime start = OffsetDateTime.now().plusDays(10).withNano(0);
        OffsetDateTime departure = start.minusHours(2);

        String json = mockMvc.perform(post(PATH).header(H, student)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(registerBody(start, departure)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.code").value("OK"))
                .andExpect(jsonPath("$.data.status").value("SCHEDULED"))
                .andExpect(jsonPath("$.data.baselineFallback").value(false))
                .andExpect(jsonPath("$.data.reminders.length()").value(5))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        String interviewId = objectMapper.readTree(json).path("data").path("interviewId").asText();

        JsonNode reminders = remindersOf(student, interviewId);
        assertThat(reminders).hasSize(5);
        assertThat(nodeTypes(reminders))
                .containsExactly("D3", "D1", "H2_DEPARTURE", "M30", "POST_REVIEW");
        for (JsonNode reminder : reminders) {
            assertThat(reminder.path("sendStatus").asText()).isEqualTo("PENDING");
        }
        assertThat(triggerAt(reminders, 0)).isEqualTo(start.minusDays(3));
        assertThat(triggerAt(reminders, 2)).isEqualTo(departure.minusHours(2));
        assertThat(triggerAt(reminders, 4)).isEqualTo(start.plusHours(2));
    }

    @Test
    @DisplayName("MVP2-M6-1 边界：departureTime 缺失 → baselineFallback=true，H2 按 startTime-2h 倒推")
    void m6Ac1BoundaryMissingDepartureFallsBackToStartMinusTwoHours() throws Exception {
        String student = "acc-m6-1-fallback";
        OffsetDateTime start = OffsetDateTime.now().plusDays(8).withNano(0);

        String json = mockMvc.perform(post(PATH).header(H, student)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(registerBody(start, null)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.baselineFallback").value(true))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        String interviewId = objectMapper.readTree(json).path("data").path("interviewId").asText();

        JsonNode reminders = remindersOf(student, interviewId);
        assertThat(nodeTypes(reminders))
                .containsExactly("D3", "D1", "H2_DEPARTURE", "M30", "POST_REVIEW");
        assertThat(triggerAt(reminders, 2)).isEqualTo(start.minusHours(2));
    }

    @Test
    @DisplayName("MVP2-M6-1 异常：startTime 早于当前或缺失 → 400 INVALID_ARGUMENT，不登记面试")
    void m6Ac1ExceptionInvalidStartTimeReturns400() throws Exception {
        String student = "acc-m6-1-past";
        OffsetDateTime past = OffsetDateTime.now().minusHours(1).withNano(0);

        mockMvc.perform(post(PATH).header(H, student)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(registerBody(past, past.minusHours(2))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_ARGUMENT"));

        mockMvc.perform(post(PATH).header(H, student)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"company\":\"验收公司\",\"position\":\"后端开发实习生\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_ARGUMENT"));

        mockMvc.perform(get("/api/v1/dashboard/sections/interviews").header(H, student))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("EMPTY"));
    }

    @Test
    @DisplayName("MVP2-M6-1 正常：改期 → 200 RESCHEDULED，按 (interview_id, node_type) 覆盖原 5 行，节点时间随新时间重算")
    void m6Ac1NormalRescheduleUpdatesSameRows() throws Exception {
        String student = "acc-m6-1-reschedule";
        OffsetDateTime start = OffsetDateTime.now().plusDays(10).withNano(0);
        String interviewId = register(student, start, start.minusHours(2));

        OffsetDateTime newStart = OffsetDateTime.now().plusDays(12).withNano(0);
        OffsetDateTime newDeparture = newStart.minusHours(3);

        String json = mockMvc.perform(patch(PATH + "/" + interviewId).header(H, student)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(updateBody(newStart, newDeparture, null)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("RESCHEDULED"))
                .andExpect(jsonPath("$.data.oldRemindersInvalidated").value(true))
                .andExpect(jsonPath("$.data.newReminders.length()").value(5))
                .andExpect(jsonPath("$.data.skippedExpiredNodes.length()").value(0))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertThat(objectMapper.readTree(json).path("data").path("interviewId").asText())
                .isEqualTo(interviewId);

        JsonNode reminders = remindersOf(student, interviewId);
        assertThat(reminders).hasSize(5);
        assertThat(nodeTypes(reminders))
                .containsExactly("D3", "D1", "H2_DEPARTURE", "M30", "POST_REVIEW");
        for (JsonNode reminder : reminders) {
            assertThat(reminder.path("sendStatus").asText()).isEqualTo("PENDING");
        }
        assertThat(triggerAt(reminders, 0)).isEqualTo(newStart.minusDays(3));
        assertThat(triggerAt(reminders, 2)).isEqualTo(newDeparture.minusHours(2));
        assertThat(triggerAt(reminders, 3)).isEqualTo(newStart.minusMinutes(30));
    }

    @Test
    @DisplayName("MVP2-M6-1 边界：改期到较近时间 → 已过期未发送节点置 CANCELLED，其余 PENDING，总行数仍 5")
    void m6Ac1BoundaryRescheduleExpiredNodesCancelled() throws Exception {
        String student = "acc-m6-1-near";
        OffsetDateTime start = OffsetDateTime.now().plusDays(10).withNano(0);
        String interviewId = register(student, start, start.minusHours(2));

        OffsetDateTime newStart = OffsetDateTime.now().plusHours(2).withNano(0);
        OffsetDateTime newDeparture = newStart.minusHours(1);

        mockMvc.perform(patch(PATH + "/" + interviewId).header(H, student)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(updateBody(newStart, newDeparture, null)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.newReminders.length()").value(2))
                .andExpect(jsonPath("$.data.skippedExpiredNodes.length()").value(3));

        JsonNode reminders = remindersOf(student, interviewId);
        assertThat(reminders).hasSize(5);
        assertThat(statusOf(reminders, "D3")).isEqualTo("CANCELLED");
        assertThat(statusOf(reminders, "D1")).isEqualTo("CANCELLED");
        assertThat(statusOf(reminders, "H2_DEPARTURE")).isEqualTo("CANCELLED");
        assertThat(statusOf(reminders, "M30")).isEqualTo("PENDING");
        assertThat(statusOf(reminders, "POST_REVIEW")).isEqualTo("PENDING");
    }

    @Test
    @DisplayName("MVP2-M6-1 正常：取消面试 → 200 CANCELLED，五个提醒节点全置 CANCELLED")
    void m6Ac1NormalCancelMarksAllNodesCancelled() throws Exception {
        String student = "acc-m6-1-cancel";
        OffsetDateTime start = OffsetDateTime.now().plusDays(9).withNano(0);
        String interviewId = register(student, start, start.minusHours(2));

        mockMvc.perform(patch(PATH + "/" + interviewId).header(H, student)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"CANCELLED\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("CANCELLED"))
                .andExpect(jsonPath("$.data.skippedExpiredNodes.length()").value(5));

        JsonNode reminders = remindersOf(student, interviewId);
        assertThat(reminders).hasSize(5);
        for (JsonNode reminder : reminders) {
            assertThat(reminder.path("sendStatus").asText()).isEqualTo("CANCELLED");
        }
    }

    @Test
    @DisplayName("MVP2-M6-1 异常：对已取消面试再次 PATCH → 409 INVALID_STATUS_TRANSITION")
    void m6Ac1ExceptionPatchCancelledInterviewReturns409() throws Exception {
        String student = "acc-m6-1-twice";
        OffsetDateTime start = OffsetDateTime.now().plusDays(7).withNano(0);
        String interviewId = register(student, start, start.minusHours(2));

        mockMvc.perform(patch(PATH + "/" + interviewId).header(H, student)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"CANCELLED\"}"))
                .andExpect(status().isOk());

        mockMvc.perform(patch(PATH + "/" + interviewId).header(H, student)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"CANCELLED\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("INVALID_STATUS_TRANSITION"));
    }

    @Test
    @DisplayName("MVP2-M6-1 异常：interviewId 不存在或非本人 → 404 RESOURCE_NOT_FOUND，不暴露存在性")
    void m6Ac1ExceptionUnknownOrOthersInterviewReturns404() throws Exception {
        String owner = "acc-m6-1-owner";
        String other = "acc-m6-1-other";
        OffsetDateTime start = OffsetDateTime.now().plusDays(6).withNano(0);
        String interviewId = register(owner, start, start.minusHours(2));

        mockMvc.perform(get(PATH + "/" + interviewId + "/reminders").header(H, other))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));

        mockMvc.perform(patch(PATH + "/" + interviewId).header(H, other)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"CANCELLED\"}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));

        mockMvc.perform(patch(PATH + "/itv_missing_404").header(H, owner)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"CANCELLED\"}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));
    }

    @Test
    @DisplayName("MVP2-M6-2 正常：到期提醒扫描 → 发送成功置 SENT，未到期节点保持 PENDING")
    void m6Ac2NormalScanMarksDueRemindersSent() throws Exception {
        String student = "acc-m6-2-ok";
        OffsetDateTime start = OffsetDateTime.now().plusMinutes(20).withNano(0);
        String interviewId = register(student, start, start.minusHours(1));

        ReminderScanService.ScanReport report = scanService.scanDueReminders();
        assertThat(report.sent()).as("D3/D1/H2_DEPARTURE/M30 共 4 个节点到期").isEqualTo(4);
        assertThat(report.failed()).isZero();

        JsonNode reminders = remindersOf(student, interviewId);
        assertThat(reminders).hasSize(5);
        assertThat(statusOf(reminders, "D3")).isEqualTo("SENT");
        assertThat(statusOf(reminders, "D1")).isEqualTo("SENT");
        assertThat(statusOf(reminders, "H2_DEPARTURE")).isEqualTo("SENT");
        assertThat(statusOf(reminders, "M30")).isEqualTo("SENT");
        assertThat(statusOf(reminders, "POST_REVIEW")).isEqualTo("PENDING");
    }

    @Test
    @DisplayName("MVP2-M6-3 边界：已发送后重复扫描 → 不重复发送、提醒仍 5 条且状态不变")
    void m6Ac3BoundaryRescanDoesNotResendOrDuplicate() throws Exception {
        String student = "acc-m6-3-ok";
        OffsetDateTime start = OffsetDateTime.now().plusMinutes(20).withNano(0);
        String interviewId = register(student, start, start.minusHours(1));

        ReminderScanService.ScanReport first = scanService.scanDueReminders();
        assertThat(first.sent()).isEqualTo(4);
        JsonNode before = remindersOf(student, interviewId);

        ReminderScanService.ScanReport second = scanService.scanDueReminders();
        assertThat(second.scanned()).isZero();
        assertThat(second.sent()).isZero();

        JsonNode after = remindersOf(student, interviewId);
        assertThat(after).hasSize(5);
        for (int i = 0; i < 5; i++) {
            assertThat(after.get(i).path("sendStatus").asText())
                    .isEqualTo(before.get(i).path("sendStatus").asText());
            assertThat(after.get(i).path("reminderId").asText())
                    .isEqualTo(before.get(i).path("reminderId").asText());
        }
    }

    private String register(String student, OffsetDateTime start, OffsetDateTime departure)
            throws Exception {
        String json = mockMvc.perform(post(PATH).header(H, student)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(registerBody(start, departure)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        return objectMapper.readTree(json).path("data").path("interviewId").asText();
    }

    private String registerBody(OffsetDateTime start, OffsetDateTime departure) throws Exception {
        ObjectNode node = objectMapper.createObjectNode();
        node.put("company", "验收公司");
        node.put("position", "后端开发实习生");
        node.put("startTime", start.toString());
        if (departure != null) {
            node.put("departureTime", departure.toString());
        }
        node.put("location", "上海市某区某大厦");
        node.put("format", "OFFLINE");
        return objectMapper.writeValueAsString(node);
    }

    private String updateBody(OffsetDateTime start, OffsetDateTime departure, String status)
            throws Exception {
        ObjectNode node = objectMapper.createObjectNode();
        if (start != null) {
            node.put("startTime", start.toString());
        }
        if (departure != null) {
            node.put("departureTime", departure.toString());
        }
        if (status != null) {
            node.put("status", status);
        }
        return objectMapper.writeValueAsString(node);
    }

    private JsonNode remindersOf(String student, String interviewId) throws Exception {
        String json = mockMvc.perform(get(PATH + "/" + interviewId + "/reminders").header(H, student))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("OK"))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        return objectMapper.readTree(json).path("data").path("reminders");
    }

    private List<String> nodeTypes(JsonNode reminders) {
        List<String> types = new ArrayList<>();
        reminders.forEach(reminder -> types.add(reminder.path("nodeType").asText()));
        return types;
    }

    private OffsetDateTime triggerAt(JsonNode reminders, int index) {
        return OffsetDateTime.parse(reminders.get(index).path("triggerAt").asText());
    }

    private String statusOf(JsonNode reminders, String nodeType) {
        for (JsonNode reminder : reminders) {
            if (nodeType.equals(reminder.path("nodeType").asText())) {
                return reminder.path("sendStatus").asText();
            }
        }
        throw new AssertionError("提醒节点缺失：" + nodeType);
    }
}
