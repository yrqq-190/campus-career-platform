package com.campus.career.holland.profile;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.campus.career.common.ApiResponse;
import com.campus.career.common.StudentNotFoundException;
import com.campus.career.holland.QuizRepository;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;

/**
 * 学号在 {@code student} 表查不到时的三处行为，对应 architecture 第 4 章通用约定（#161）。
 *
 * <p>为什么单独一个类：这条口径横跨服务层与失败响应层，放在 {@code MybatisProfileRepositoryTest}
 * 里只能验到仓储，放在 {@code ProfileControllerTest} 里要跑整条 Spring 链路且内存仓储永远说
 * 学号存在，造不出该场景。这里用 mock 把两层各自钉住。
 */
class ProfileUnknownStudentTest {

    private static final String UNKNOWN = "nobody";

    private QuizRepository quizRepository;
    private ProfileRepository profileRepository;
    private ProfileService service;

    @BeforeEach
    void setUp() {
        quizRepository = mock(QuizRepository.class);
        profileRepository = mock(ProfileRepository.class);
        service = new ProfileService(
                quizRepository,
                mock(ResumeProfileSource.class),
                mock(StudentIntentRepository.class),
                profileRepository,
                mock(ProfileSynthesizer.class));
    }

    @Test
    @DisplayName("读画像：学号不存在抛 StudentNotFoundException，转成 404 而不是 data:null")
    void currentRejectsUnknownStudent() {
        when(profileRepository.studentExists(UNKNOWN)).thenReturn(false);

        assertThatThrownBy(() -> service.current(UNKNOWN))
                .isInstanceOf(StudentNotFoundException.class);
    }

    @Test
    @DisplayName("读画像：学号存在但没有画像，返回空，由上层转成 200 + data:null")
    void currentAllowsKnownStudentWithoutProfile() {
        when(profileRepository.studentExists(UNKNOWN)).thenReturn(true);
        when(profileRepository.find(UNKNOWN)).thenReturn(Optional.empty());

        assertThat(service.current(UNKNOWN)).isEmpty();
    }

    @Test
    @DisplayName("重新生成：学号不存在优先报 404，不能误报 422 问卷未提交")
    void regenerateChecksStudentBeforeQuizState() {
        when(profileRepository.studentExists(UNKNOWN)).thenReturn(false);

        assertThatThrownBy(() -> service.regenerate(UNKNOWN))
                .isInstanceOf(StudentNotFoundException.class);
    }

    @Test
    @DisplayName("写意向：学号不存在同样 404，不能把意向挂到一个不存在的账号上")
    void saveIntentRejectsUnknownStudent() {
        when(profileRepository.studentExists(UNKNOWN)).thenReturn(false);

        assertThatThrownBy(() -> service.saveIntent(UNKNOWN, StudentIntent.empty()))
                .isInstanceOf(StudentNotFoundException.class);
    }

    @Test
    @DisplayName("失败响应：404，code 为 NOT_FOUND，不进 ErrorCode 白名单")
    void adviceReturns404WithNotFoundCode() {
        ProfileExceptionAdvice advice = new ProfileExceptionAdvice();
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/v1/holland/profile");

        ResponseEntity<ApiResponse<Void>> response =
                advice.handleStudentNotFound(new StudentNotFoundException(UNKNOWN), request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().code()).isEqualTo("NOT_FOUND");
        assertThat(response.getBody().data()).isNull();
    }
}
