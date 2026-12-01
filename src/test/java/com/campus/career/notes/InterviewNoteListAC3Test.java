package com.campus.career.notes;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.campus.career.holland.profile.InMemoryProfileRepository;
import com.campus.career.holland.profile.dto.DirectionView;
import com.campus.career.holland.profile.dto.ProfileView;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

/**
 * M7 面经列表 AC-3 契约测试：无匹配空态、画像方向缺失降级、空态后再筛选。
 */
@SpringBootTest
@AutoConfigureMockMvc
class InterviewNoteListAC3Test {

    private static final String H = "X-Student-Id";
    private static final String PATH = "/api/v1/interview-notes";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private InMemoryProfileRepository profiles;

    @Test
    @DisplayName("AC-3：筛选无匹配返回 200 空数组，结构字段齐全，不报错")
    void noMatchReturnsEmpty() throws Exception {
        mockMvc.perform(get(PATH)
                        .header(H, "m7-ac3-nomatch")
                        .param("direction", "后端开发")
                        .param("source", "某技术论坛"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(0))
                .andExpect(jsonPath("$.data.items").isArray())
                .andExpect(jsonPath("$.data.items").isEmpty())
                .andExpect(jsonPath("$.data.personalizationApplied").exists())
                .andExpect(jsonPath("$.data.page").value(1))
                .andExpect(jsonPath("$.data.pageSize").value(10));
    }

    @Test
    @DisplayName("AC-3：画像方向缺失时 personalizationApplied=false，返回默认列表")
    void missingProfileDirectionDisablesPersonalization() throws Exception {
        mockMvc.perform(get(PATH).header(H, "m7-ac3-noprofile"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.personalizationApplied").value(false))
                .andExpect(jsonPath("$.data.total").value(6));
    }

    @Test
    @DisplayName("AC-3：画像方向存在时 personalizationApplied=true")
    void presentProfileDirectionEnablesPersonalization() throws Exception {
        String student = "m7-ac3-withprofile";
        profiles.replace(student, new ProfileView(
                List.of(new DirectionView("后端开发", "兴趣维度 R、I 支撑")),
                List.of(), List.of(), List.of()), Map.of());

        mockMvc.perform(get(PATH).header(H, student))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.personalizationApplied").value(true));
    }

    @Test
    @DisplayName("AC-3：空态后带新筛选条件重新请求成功，仍可手动筛选")
    void filterAgainAfterEmpty() throws Exception {
        mockMvc.perform(get(PATH)
                        .header(H, "m7-ac3-retry")
                        .param("direction", "后端开发")
                        .param("source", "某技术论坛"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items").isEmpty());

        mockMvc.perform(get(PATH).header(H, "m7-ac3-retry").param("direction", "后端开发"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(3))
                .andExpect(jsonPath("$.data.items.length()").value(3));
    }
}
