package com.campus.career.notes;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

/**
 * M7 面经列表 AC-1 契约测试：筛选、仅外链无正文、分页与参数 400。
 *
 * <p>数据来自 InMemoryInterviewNoteRepository 的固定样例；各用例用独立学生标识隔离。
 */
@SpringBootTest
@AutoConfigureMockMvc
class InterviewNoteListAC1Test {

    private static final String H = "X-Student-Id";
    private static final String PATH = "/api/v1/interview-notes";

    @Autowired
    private MockMvc mockMvc;

    @Test
    @DisplayName("AC-1：按方向筛选，仅返回该方向的记录")
    void filterByDirection() throws Exception {
        mockMvc.perform(get(PATH).header(H, "m7-ac1-direction").param("direction", "后端开发"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("OK"))
                .andExpect(jsonPath("$.data.total").value(3))
                .andExpect(jsonPath("$.data.items.length()").value(3))
                .andExpect(jsonPath("$.data.items[?(@.direction != '后端开发')]").isEmpty());
    }

    @Test
    @DisplayName("AC-1：按来源筛选")
    void filterBySource() throws Exception {
        mockMvc.perform(get(PATH).header(H, "m7-ac1-source").param("source", "某技术论坛"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(2))
                .andExpect(jsonPath("$.data.items.length()").value(2));
    }

    @Test
    @DisplayName("AC-1：岗位关键词按包含匹配")
    void filterByPositionKeyword() throws Exception {
        mockMvc.perform(get(PATH).header(H, "m7-ac1-position").param("position", "Java"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(2));
    }

    @Test
    @DisplayName("AC-1：每条仅含外链与来源，不含面经正文字段")
    void itemsOnlyHoldExternalLinks() throws Exception {
        mockMvc.perform(get(PATH).header(H, "m7-ac1-link").param("pageSize", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items[0].url").exists())
                .andExpect(jsonPath("$.data.items[0].source").exists())
                .andExpect(jsonPath("$.data.items[0].content").doesNotExist())
                .andExpect(jsonPath("$.data.items[0].body").doesNotExist())
                .andExpect(jsonPath("$.data.items[0].articleText").doesNotExist());
    }

    @Test
    @DisplayName("AC-1：分页参数生效，单页条数不超过 pageSize")
    void paginationApplies() throws Exception {
        mockMvc.perform(get(PATH).header(H, "m7-ac1-page").param("pageSize", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.page").value(1))
                .andExpect(jsonPath("$.data.pageSize").value(2))
                .andExpect(jsonPath("$.data.total").value(6))
                .andExpect(jsonPath("$.data.items.length()").value(2));
    }

    @Test
    @DisplayName("AC-1：page 越界返回 400")
    void invalidPageReturns400() throws Exception {
        mockMvc.perform(get(PATH).header(H, "m7-ac1-badpage").param("page", "0"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
    }

    @Test
    @DisplayName("AC-1：pageSize 超过 100 返回 400")
    void oversizedPageSizeReturns400() throws Exception {
        mockMvc.perform(get(PATH).header(H, "m7-ac1-badsize").param("pageSize", "101"))
                .andExpect(status().isBadRequest());
    }
}
