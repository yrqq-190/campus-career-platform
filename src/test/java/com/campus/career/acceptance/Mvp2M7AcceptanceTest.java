package com.campus.career.acceptance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.charset.StandardCharsets;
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
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

/**
 * T22（Issue #220）验收测试：MVP2-M7-1 ~ M7-3（面经外链发布、列表分页筛选、幂等）。
 *
 * <p>发布用例会向共享内存仓储新增记录，类结束销毁上下文，避免污染 MVP1 列表固定 6 条的断言
 * （与 {@code InterviewNotePublishM7Test} 同一处理）。
 */
@SpringBootTest
@AutoConfigureMockMvc
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class Mvp2M7AcceptanceTest {

    private static final String H = "X-Student-Id";
    private static final String PATH = "/api/v1/interview-notes";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    @DisplayName("MVP2-M7-1 正常：合法 url + 元信息（不含正文）→ 201，isDemo=false，列表可按条件查回")
    void m7Ac1NormalPublishPersistsAndIsListed() throws Exception {
        String student = "acc-m7-1-ok";
        String url = "https://example.com/notes/acc-m7-1-ok";

        mockMvc.perform(post(PATH).header(H, student)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"url\":\"" + url + "\",\"source\":\"验收来源\","
                                + "\"company\":\"验收公司\",\"position\":\"验收发布岗位\","
                                + "\"direction\":\"验收发布方向\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.code").value("OK"))
                .andExpect(jsonPath("$.data.noteId").isNotEmpty())
                .andExpect(jsonPath("$.data.url").value(url))
                .andExpect(jsonPath("$.data.isDemo").value(false))
                .andExpect(jsonPath("$.data.linkStatus").value("PENDING"));

        mockMvc.perform(get(PATH).header(H, student)
                        .param("position", "验收发布岗位")
                        .param("direction", "验收发布方向")
                        .param("source", "验收来源"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(1))
                .andExpect(jsonPath("$.data.items[0].url").value(url))
                .andExpect(jsonPath("$.data.items[0].isDemo").value(false))
                .andExpect(jsonPath("$.data.items[0].company").value("验收公司"))
                .andExpect(jsonPath("$.data.items[0].content").doesNotExist())
                .andExpect(jsonPath("$.data.items[0].body").doesNotExist());
    }

    @Test
    @DisplayName("MVP2-M7-1 边界：缺 X-Student-Id 头仍 201，收录人回落 demo-student")
    void m7Ac1BoundaryMissingHeaderFallsBackToDemoStudent() throws Exception {
        String url = "https://example.com/notes/acc-m7-1-noheader";

        mockMvc.perform(post(PATH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"url\":\"" + url + "\",\"position\":\"验收无头岗位\","
                                + "\"direction\":\"验收无头方向\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.isDemo").value(false));

        mockMvc.perform(get(PATH).header(H, "demo-student").param("position", "验收无头岗位"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(1))
                .andExpect(jsonPath("$.data.items[0].url").value(url));
    }

    @Test
    @DisplayName("MVP2-M7-1 异常：缺 url / 非 http(s) / 携带正文 → 400 INVALID_ARGUMENT，不写库")
    void m7Ac1ExceptionInvalidPayloadsRejected() throws Exception {
        String student = "acc-m7-1-bad";
        List<String> payloads = List.of(
                "{\"source\":\"验收-非法来源\"}",
                "{\"url\":\"ftp://example.com/notes/ftp\",\"source\":\"验收-非法来源\"}",
                "{\"url\":\"https://example.com/notes/with-body\","
                        + "\"source\":\"验收-非法来源\",\"body\":\"正文\"}",
                "{\"url\":\"https://example.com/notes/with-content\","
                        + "\"source\":\"验收-非法来源\",\"content\":\"正文\"}");

        for (String payload : payloads) {
            mockMvc.perform(post(PATH).header(H, student)
                            .contentType(MediaType.APPLICATION_JSON).content(payload))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("INVALID_ARGUMENT"));
        }

        mockMvc.perform(get(PATH).header(H, student).param("source", "验收-非法来源"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(0));
    }

    @Test
    @DisplayName("MVP2-M7-2 正常：page / pageSize 分页且 position / direction / source 筛选命中")
    void m7Ac2NormalPaginationAndFilters() throws Exception {
        String student = "acc-m7-2-page";
        publish(student, "https://example.com/notes/acc-m7-2-1", "验收分页岗位", "验收分页方向", "验收分页来源");
        publish(student, "https://example.com/notes/acc-m7-2-2", "验收分页岗位", "验收分页方向", "验收分页来源");

        mockMvc.perform(get(PATH).header(H, student)
                        .param("position", "验收分页岗位")
                        .param("direction", "验收分页方向")
                        .param("source", "验收分页来源")
                        .param("page", "1").param("pageSize", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.page").value(1))
                .andExpect(jsonPath("$.data.pageSize").value(1))
                .andExpect(jsonPath("$.data.total").value(2))
                .andExpect(jsonPath("$.data.items.length()").value(1));

        mockMvc.perform(get(PATH).header(H, student)
                        .param("position", "验收分页岗位")
                        .param("page", "2").param("pageSize", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.page").value(2))
                .andExpect(jsonPath("$.data.total").value(2))
                .andExpect(jsonPath("$.data.items.length()").value(1));

        mockMvc.perform(get(PATH).header(H, student)
                        .param("position", "验收分页岗位")
                        .param("page", "3").param("pageSize", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(2))
                .andExpect(jsonPath("$.data.items.length()").value(0));
    }

    @Test
    @DisplayName("MVP2-M7-2 边界：pageSize=100 正常；pageSize>100 → 400 INVALID_ARGUMENT；page/pageSize<1 → 400")
    void m7Ac2BoundaryPageParamBounds() throws Exception {
        String student = "acc-m7-2-bounds";

        mockMvc.perform(get(PATH).header(H, student).param("pageSize", "100"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.pageSize").value(100));

        mockMvc.perform(get(PATH).header(H, student).param("pageSize", "101"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_ARGUMENT"));

        mockMvc.perform(get(PATH).header(H, student).param("page", "0"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));

        mockMvc.perform(get(PATH).header(H, student).param("pageSize", "0"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
    }

    @Test
    @DisplayName("MVP2-M7-2 正常：失效外链标 INVALID 并给 retryUrl，非失效不给")
    void m7Ac2NormalInvalidLinkCarriesRetryUrl() throws Exception {
        String json = mockMvc.perform(get(PATH).header(H, "acc-m7-2-retry")
                        .param("direction", "前端开发")
                        .param("source", "某技术论坛"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(2))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);

        JsonNode items = objectMapper.readTree(json).path("data").path("items");
        int invalidCount = 0;
        for (JsonNode item : items) {
            if ("INVALID".equals(item.path("linkStatus").asText())) {
                invalidCount++;
                assertThat(item.path("retryUrl").asText()).startsWith("https://");
            } else {
                assertThat(item.has("retryUrl")).isFalse();
            }
        }
        assertThat(invalidCount).isBetween(1, 2);
    }

    @Test
    @DisplayName("MVP2-M7-3 异常：同学生重复发布同一 url → 409 DUPLICATE_RESOURCE，不新增记录")
    void m7Ac3ExceptionDuplicateSameStudentReturns409() throws Exception {
        String student = "acc-m7-3-dup";
        String url = "https://example.com/notes/acc-m7-3-dup";

        publish(student, url, "验收重复岗位", "验收重复方向", "验收重复来源");
        mockMvc.perform(post(PATH).header(H, student)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"url\":\"" + url + "\",\"position\":\"验收重复岗位\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("DUPLICATE_RESOURCE"));

        mockMvc.perform(get(PATH).header(H, student).param("position", "验收重复岗位"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(1));
    }

    @Test
    @DisplayName("MVP2-M7-3 边界：跨学生发布同一链接 → 各自 201，互不拦截")
    void m7Ac3BoundaryCrossStudentSameUrlAllowed() throws Exception {
        String url = "https://example.com/notes/acc-m7-3-cross";

        mockMvc.perform(post(PATH).header(H, "acc-m7-3-cross-a")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"url\":\"" + url + "\",\"position\":\"验收跨学生岗位\"}"))
                .andExpect(status().isCreated());
        mockMvc.perform(post(PATH).header(H, "acc-m7-3-cross-b")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"url\":\"" + url + "\",\"position\":\"验收跨学生岗位\"}"))
                .andExpect(status().isCreated());

        // 列表是全局面经（不按学生隔离），两位学生各自成功收录后同岗位下共 2 条
        mockMvc.perform(get(PATH).header(H, "acc-m7-3-cross-a").param("position", "验收跨学生岗位"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(2))
                .andExpect(jsonPath("$.data.items[0].url").value(url))
                .andExpect(jsonPath("$.data.items[1].url").value(url));
    }

    @Test
    @DisplayName("MVP2-M7-3 边界：同学生并发发布同一 url → 仅 1 个 201，其余 409 DUPLICATE_RESOURCE")
    void m7Ac3BoundaryConcurrentPublishOnlyOneSucceeds() throws Exception {
        String student = "acc-m7-3-concurrent";
        String url = "https://example.com/notes/acc-m7-3-concurrent";
        String body = "{\"url\":\"" + url + "\",\"position\":\"验收并发岗位\"}";
        int threads = 6;

        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch ready = new CountDownLatch(threads);
        CountDownLatch go = new CountDownLatch(1);
        List<Future<Outcome>> futures = new ArrayList<>();
        try {
            for (int i = 0; i < threads; i++) {
                futures.add(pool.submit(() -> {
                    ready.countDown();
                    go.await(10, TimeUnit.SECONDS);
                    MvcResult result = mockMvc.perform(post(PATH).header(H, student)
                                    .contentType(MediaType.APPLICATION_JSON).content(body))
                            .andReturn();
                    String json = result.getResponse().getContentAsString(StandardCharsets.UTF_8);
                    return new Outcome(result.getResponse().getStatus(),
                            objectMapper.readTree(json).path("code").asText());
                }));
            }
            assertThat(ready.await(10, TimeUnit.SECONDS)).isTrue();
            go.countDown();

            int created = 0;
            int duplicated = 0;
            for (Future<Outcome> future : futures) {
                Outcome outcome = future.get(15, TimeUnit.SECONDS);
                if (outcome.status() == 201) {
                    assertThat(outcome.code()).isEqualTo("OK");
                    created++;
                } else {
                    assertThat(outcome.status()).isEqualTo(409);
                    assertThat(outcome.code()).isEqualTo("DUPLICATE_RESOURCE");
                    duplicated++;
                }
            }
            assertThat(created).isEqualTo(1);
            assertThat(duplicated).isEqualTo(threads - 1);
        } finally {
            pool.shutdownNow();
        }

        mockMvc.perform(get(PATH).header(H, student).param("position", "验收并发岗位"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(1));
    }

    private record Outcome(int status, String code) {
    }

    private void publish(String student, String url, String position, String direction, String source)
            throws Exception {
        mockMvc.perform(post(PATH).header(H, student)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"url\":\"" + url + "\",\"position\":\"" + position
                                + "\",\"direction\":\"" + direction + "\",\"source\":\"" + source + "\"}"))
                .andExpect(status().isCreated());
    }
}
