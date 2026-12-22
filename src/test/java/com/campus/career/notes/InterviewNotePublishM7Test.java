package com.campus.career.notes;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.web.servlet.MockMvc;

/**
 * T17（Issue #213）契约测试：MVP2-M7-1 发布外链、M7-2 列表分页筛选与失效兜底、M7-3 幂等。
 *
 * <p>发布用例会向共享内存仓储新增记录，类结束销毁上下文，避免污染 MVP1 列表固定 6 条的断言。
 */
@SpringBootTest
@AutoConfigureMockMvc
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class InterviewNotePublishM7Test {

    private static final String H = "X-Student-Id";
    private static final String PATH = "/api/v1/interview-notes";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private InterviewNoteRepository repository;

    @Test
    @DisplayName("MVP2-M7-1：合法 url + 元信息（不含正文）→ 201，新增 1 条且 isDemo=false")
    void publishReturns201AndPersistsMetadata() throws Exception {
        String url = "https://example.com/notes/t17-publish-1";
        mockMvc.perform(post(PATH)
                        .header(H, "m7-t17-publish")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"url\":\"" + url + "\",\"source\":\"T17来源\","
                                + "\"company\":\"T17科技\",\"position\":\"T17后端开发\","
                                + "\"direction\":\"T17方向\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.code").value("OK"))
                .andExpect(jsonPath("$.data.noteId").isNotEmpty())
                .andExpect(jsonPath("$.data.url").value(url))
                .andExpect(jsonPath("$.data.company").value("T17科技"))
                .andExpect(jsonPath("$.data.linkStatus").value("PENDING"))
                .andExpect(jsonPath("$.data.isDemo").value(false));

        List<InterviewNote> saved = notesWithUrl(url);
        assertThat(saved).hasSize(1);
        assertThat(saved.get(0).studentId()).isEqualTo("m7-t17-publish");
        assertThat(saved.get(0).isDemo()).isFalse();
        assertThat(saved.get(0).company()).isEqualTo("T17科技");
    }

    @Test
    @DisplayName("边界：缺 X-Student-Id 头仍 201，收录人为 demo-student")
    void publishWithoutHeaderFallsBackToDemoStudent() throws Exception {
        String url = "https://example.com/notes/t17-no-header";
        mockMvc.perform(post(PATH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"url\":\"" + url + "\",\"position\":\"T17无头岗位\","
                                + "\"direction\":\"T17无头方向\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.isDemo").value(false));

        List<InterviewNote> saved = notesWithUrl(url);
        assertThat(saved).hasSize(1);
        assertThat(saved.get(0).studentId()).isEqualTo("demo-student");
    }

    @Test
    @DisplayName("异常：缺 url / url 非法 / 非 http(s) / 携带正文 → 400 INVALID_ARGUMENT 不写库")
    void invalidPublishRequestsAreRejected() throws Exception {
        int before = repository.findAll().size();
        String base = "https://example.com/notes/t17-rejected";

        expectPublish400("m7-t17-invalid", "{}");
        expectPublish400("m7-t17-invalid", "{\"url\":\"not-a-url\"}");
        expectPublish400("m7-t17-invalid", "{\"url\":\"ftp://example.com/notes/1\"}");
        expectPublish400("m7-t17-invalid", "{\"url\":\"" + base + "\",\"content\":\"正文\"}");
        expectPublish400("m7-t17-invalid", "{\"url\":\"" + base + "\",\"body\":\"正文\"}");
        expectPublish400("m7-t17-invalid", "{");

        assertThat(repository.findAll()).hasSize(before);
        assertThat(notesWithUrl(base)).isEmpty();
    }

    @Test
    @DisplayName("MVP2-M7-3：同学生重复同一 url → 409 DUPLICATE_RESOURCE，不新增")
    void sameStudentDuplicateReturns409() throws Exception {
        String url = "https://example.com/notes/t17-dup";
        String body = "{\"url\":\"" + url + "\",\"source\":\"T17来源\","
                + "\"position\":\"T17重复岗位\",\"direction\":\"T17重复方向\"}";

        mockMvc.perform(post(PATH).header(H, "m7-t17-dup").contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated());

        mockMvc.perform(post(PATH).header(H, "m7-t17-dup").contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("DUPLICATE_RESOURCE"));

        assertThat(notesWithUrl(url)).hasSize(1);
    }

    @Test
    @DisplayName("边界：跨学生发布同一链接 → 各自 201，互不拦截")
    void differentStudentsSameUrlBothCreated() throws Exception {
        String url = "https://example.com/notes/t17-cross";
        String body = "{\"url\":\"" + url + "\",\"source\":\"T17来源\","
                + "\"position\":\"T17跨学生岗位\",\"direction\":\"T17跨学生方向\"}";

        mockMvc.perform(post(PATH).header(H, "m7-t17-cross-a")
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.isDemo").value(false));

        mockMvc.perform(post(PATH).header(H, "m7-t17-cross-b")
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.isDemo").value(false));

        List<InterviewNote> saved = notesWithUrl(url);
        assertThat(saved).hasSize(2);
        assertThat(saved).allMatch(note -> !note.isDemo());
    }

    @Test
    @DisplayName("MVP2-M7-2：列表分页与 position / direction / source 筛选生效，返回新增记录")
    void listFiltersAndPaginatesPublishedNote() throws Exception {
        mockMvc.perform(post(PATH)
                        .header(H, "m7-t17-list")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"url\":\"https://example.com/notes/t17-list\","
                                + "\"source\":\"T17筛选用来源\",\"company\":\"T17筛选公司\","
                                + "\"position\":\"T17筛选岗位\",\"direction\":\"T17筛选方向\"}"))
                .andExpect(status().isCreated());

        mockMvc.perform(get(PATH)
                        .header(H, "m7-t17-list")
                        .param("position", "T17筛选岗位")
                        .param("direction", "T17筛选方向")
                        .param("source", "T17筛选用来源")
                        .param("page", "1")
                        .param("pageSize", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("OK"))
                .andExpect(jsonPath("$.data.page").value(1))
                .andExpect(jsonPath("$.data.pageSize").value(10))
                .andExpect(jsonPath("$.data.total").value(1))
                .andExpect(jsonPath("$.data.items.length()").value(1))
                .andExpect(jsonPath("$.data.items[0].url")
                        .value("https://example.com/notes/t17-list"))
                .andExpect(jsonPath("$.data.items[0].company").value("T17筛选公司"))
                .andExpect(jsonPath("$.data.items[0].linkStatus").value("PENDING"))
                .andExpect(jsonPath("$.data.items[0].isDemo").value(false))
                .andExpect(jsonPath("$.data.items[0].content").doesNotExist())
                .andExpect(jsonPath("$.data.items[0].body").doesNotExist());
    }

    @Test
    @DisplayName("MVP2-M7-2：失效外链标 INVALID 并给 retryUrl，非失效不给")
    void invalidLinkGetsRetryUrl() throws Exception {
        String json = mockMvc.perform(get(PATH)
                        .header(H, "m7-t17-retry")
                        .param("direction", "前端开发")
                        .param("source", "某技术论坛"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(2))
                .andReturn().getResponse().getContentAsString();

        JsonNode items = objectMapper.readTree(json).path("data").path("items");
        boolean foundInvalid = false;
        for (JsonNode item : items) {
            if ("INVALID".equals(item.path("linkStatus").asText())) {
                foundInvalid = true;
                assertThat(item.path("retryUrl").asText()).startsWith("https://");
            } else {
                assertThat(item.has("retryUrl")).isFalse();
            }
        }
        assertThat(foundInvalid).isTrue();
    }

    @Test
    @DisplayName("MVP2-M7-2：pageSize > 100 → 400 INVALID_ARGUMENT；pageSize=100 正常")
    void oversizedPageSizeReturns400InvalidArgument() throws Exception {
        mockMvc.perform(get(PATH).header(H, "m7-t17-page").param("pageSize", "101"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_ARGUMENT"));

        mockMvc.perform(get(PATH).header(H, "m7-t17-page").param("pageSize", "100"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("OK"));
    }

    private void expectPublish400(String student, String content) throws Exception {
        mockMvc.perform(post(PATH)
                        .header(H, student)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(content))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_ARGUMENT"));
    }

    private List<InterviewNote> notesWithUrl(String url) {
        return repository.findAll().stream()
                .filter(note -> url.equals(note.url()))
                .toList();
    }
}
