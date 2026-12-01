package com.campus.career.notes;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.web.servlet.MockMvc;

/**
 * M7 面经列表可空字段防御：db/schema.sql 中 direction、position 允许为空，
 * 带筛选请求时 null 字段不得 NPE 落 500，且分页仍正常。
 *
 * <p>本类额外写入一条可空记录，{@link DirtiesContext} 保证类结束后上下文销毁，
 * 不污染其它测试类依赖的 6 条预置数据。
 */
@SpringBootTest
@AutoConfigureMockMvc
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class InterviewNoteNullFieldTest {

    private static final String H = "X-Student-Id";
    private static final String PATH = "/api/v1/interview-notes";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private InMemoryInterviewNoteRepository notes;

    @BeforeEach
    void seedNullFieldNote() {
        notes.save(new InterviewNote("n_007", "https://example.com/notes/7",
                "某公开招聘社区", null, null, "OK", null, null, false));
    }

    @Test
    @DisplayName("可空字段：direction 为 null 的记录在方向筛选时不报错，且不参与匹配")
    void nullDirectionDoesNotCrashDirectionFilter() throws Exception {
        mockMvc.perform(get(PATH).header(H, "m7-null-dir").param("direction", "后端开发"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(3))
                .andExpect(jsonPath("$.data.items.length()").value(3));
    }

    @Test
    @DisplayName("可空字段：position 为 null 的记录在岗位关键词筛选时不报错，且不参与匹配")
    void nullPositionDoesNotCrashPositionFilter() throws Exception {
        mockMvc.perform(get(PATH).header(H, "m7-null-pos").param("position", "Java"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(2))
                .andExpect(jsonPath("$.data.items.length()").value(2));
    }

    @Test
    @DisplayName("可空字段：无筛选时 null 记录正常列出，null 字段省略且分页正确")
    void nullFieldNoteStillListedAndPaginates() throws Exception {
        mockMvc.perform(get(PATH).header(H, "m7-null-list"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(7))
                .andExpect(jsonPath("$.data.items[6].noteId").value("n_007"))
                .andExpect(jsonPath("$.data.items[6].direction").doesNotExist())
                .andExpect(jsonPath("$.data.items[6].position").doesNotExist());

        mockMvc.perform(get(PATH)
                        .header(H, "m7-null-list").param("page", "4").param("pageSize", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(7))
                .andExpect(jsonPath("$.data.items.length()").value(1))
                .andExpect(jsonPath("$.data.items[0].noteId").value("n_007"));
    }
}