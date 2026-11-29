package com.campus.career.holland.profile;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;

/**
 * M1 → M2 的端到端用例，对应 Issue #170 与 module-02 AC-2、AC-5。
 *
 * <h2>为什么这个类不激活 {@code test} profile</h2>
 * <p>它要验的正是「生产装配下画像能不能读到 M1 的正式档案」，所以必须让
 * {@link ArchiveResumeProfileSource} 真实注入，而不是 {@code test} profile 里的内存占位。
 * 同一套上下文里，档案、意向、画像都走内存仓库实现（持久化那份 PR 尚未合入），
 * 但**画像的数据入口是真实的适配器**——这条正是 #170 修的那个缺口。
 *
 * <h2>为什么不用 {@code resumeSource.put()} 铺数据</h2>
 * <p>用 {@code put()} 就等于绕过接线，把被修的缺口重新遮住：无论 {@code ArchiveResumeProfileSource}
 * 有没有进容器，用例都会绿。这里全程走 HTTP：4.1.1 上传 → 4.1.2 确认入库 → 4.1.3 读回 →
 * 4.2 问卷 → 4.2.3 画像 → 4.3.1 推荐，任何一环断开都会失败。
 *
 * <p>上传的字节只用于过 4.1.1 的文件头与扩展名校验，解析走 {@code MockResumeParseModel}，
 * 不读文件内容，所以这个假的 PDF 头不会影响解析结果。
 */
@SpringBootTest
@AutoConfigureMockMvc
class ProfileResumeEndToEndTest {

    private static final String H = "X-Student-Id";

    /** 只需前四个字节是 {@code %PDF}，其余内容不参与解析。 */
    private static final byte[] FAKE_PDF =
            "%PDF-1.4\n1 0 obj\n<<>>\nendobj\ntrailer\n<<>>\n%%EOF\n".getBytes(StandardCharsets.US_ASCII);

    @Autowired
    private MockMvc mockMvc;

    @Test
    @DisplayName("#170 端到端：上传 → 确认入库 → 问卷 → 画像理由含已确认技能")
    void confirmedResumeReachesProfile() throws Exception {
        String student = "p-e2e-confirmed";

        // 4.1.1 上传解析：只落暂存区，正式档案还没有记录
        mockMvc.perform(multipart("/api/v1/resumes").file(pdf()).header(H, student))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.status").value("PENDING_CONFIRM"));

        // 4.1.2 确认入库：这一步之后 ConfirmedResumeRepository 里才有记录
        mockMvc.perform(post("/api/v1/resumes/confirm")
                        .header(H, student)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(confirmBody("[\"Java\",\"SQL\",\"Git\"]")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("CONFIRMED"))
                .andExpect(jsonPath("$.data.skillCount").value(3));

        // 4.1.3 读得回来，说明写的是正式档案而不是暂存区
        mockMvc.perform(get("/api/v1/resumes/current").header(H, student))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("CONFIRMED"))
                .andExpect(jsonPath("$.data.skills", hasSize(3)));

        answerAll(student);

        // 4.2.3 画像：理由必须引用技能，skillGaps 是数组而不是降级标记对象
        mockMvc.perform(post("/api/v1/holland/submissions").header(H, student))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.profile.directions", hasSize(4)))
                .andExpect(jsonPath("$.data.profile.directions[0].reason", containsString("已具备")))
                // 缺陷原文：这句话在修复前必然出现
                .andExpect(jsonPath("$.data.profile.directions[0].reason",
                        not(containsString("简历尚未确认"))))
                .andExpect(jsonPath("$.data.profile.skillGaps").isArray())
                .andExpect(jsonPath("$.data.profile.skillGaps.status").doesNotExist());

        // 4.2.4 读回同一份，不依赖提交响应也能拿到个性化结果
        mockMvc.perform(get("/api/v1/holland/profile").header(H, student))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.directions[0].reason", containsString("已具备")));

        // 4.3.1 推荐：M3 读的是同一个 ResumeProfileSource，降级标记应当一起消失
        mockMvc.perform(get("/api/v1/jobs/recommendations").header(H, student))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items").isArray())
                .andExpect(jsonPath("$.data.status").doesNotExist());
    }

    @Test
    @DisplayName("#170 反向保护：只上传不确认，画像仍按 AC-5 降级，接线没有把降级吃掉")
    void unconfirmedResumeStillDegrades() throws Exception {
        String student = "p-e2e-unconfirmed";

        // 上传了，但学生没有点确认：暂存区有内容，正式档案仍然是空
        mockMvc.perform(multipart("/api/v1/resumes").file(pdf()).header(H, student))
                .andExpect(status().isCreated());

        answerAll(student);

        mockMvc.perform(post("/api/v1/holland/submissions").header(H, student))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.profile.directions", hasSize(4)))
                .andExpect(jsonPath("$.data.profile.directions[0].reason",
                        containsString("简历尚未确认")))
                .andExpect(jsonPath("$.data.profile.skillGaps.status").value("PROFILE_SKILL_MISSING"));
    }

    private MockMultipartFile pdf() {
        return new MockMultipartFile("file", "resume.pdf", "application/pdf", FAKE_PDF);
    }

    private static String confirmBody(String skillsJson) {
        return """
                {"resumeId":"r-e2e","education":[],"skills":%s,"projects":[],"internships":[]}
                """.formatted(skillsJson);
    }

    private void answerAll(String studentId) throws Exception {
        for (int i = 1; i <= 30; i++) {
            mockMvc.perform(put("/api/v1/holland/answers")
                            .header(H, studentId)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"questionId\":" + i + ",\"option\":3}"))
                    .andExpect(status().isOk());
        }
    }
}
