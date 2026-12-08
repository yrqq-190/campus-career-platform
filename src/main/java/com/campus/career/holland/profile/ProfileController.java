package com.campus.career.holland.profile;

import com.campus.career.common.ApiResponse;
import com.campus.career.common.RequestIdFilter;
import com.campus.career.common.StudentIdentity;
import com.campus.career.holland.QuizController;
import com.campus.career.holland.profile.dto.ProfileResponse;
import com.campus.career.holland.profile.dto.ProfileView;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 画像相关的 API 层，对应 docs/architecture.md 4.2.4、4.2.5 与 4.2.7。
 *
 * <p>与 {@link QuizController} 共用 {@code /api/v1/holland} 前缀但拆成两个类：
 * 问卷是「作答与计分」，画像是「合成与读取」，两组端点的输入输出和生命周期都不一样，
 * 塞进一个类会让依赖变成一堆可选分支。路径本身不冲突，Spring 按具体路径分别路由。
 */
@RestController
@RequestMapping("/api/v1/holland")
public class ProfileController {

    private final ProfileService service;

    public ProfileController(ProfileService service) {
        this.service = service;
    }

    /** 读取当前画像（4.2.4）。尚未生成时返回 {@code "data": null}，不报错。 */
    @GetMapping("/profile")
    public ResponseEntity<ProfileResponse> current(
            @RequestHeader(value = StudentIdentity.HEADER, required = false) String studentHeader,
            HttpServletRequest request) {
        ProfileView profile = service.current(StudentIdentity.resolve(studentHeader)).orElse(null);
        return ResponseEntity.ok(ProfileResponse.ok(requestId(request), profile));
    }

    /** 重新生成并整体替换旧画像（4.2.5、AC-3）。 */
    @PostMapping("/profile/regenerate")
    public ResponseEntity<ProfileResponse> regenerate(
            @RequestHeader(value = StudentIdentity.HEADER, required = false) String studentHeader,
            HttpServletRequest request) {
        ProfileView profile = service.regenerate(StudentIdentity.resolve(studentHeader));
        return ResponseEntity.ok(ProfileResponse.ok(requestId(request), profile));
    }

    /**
     * 保存求职意向（4.2.7、AC-2 的 Given 来源）。
     *
     * <p>AC-2 的 Given 是「意向城市填了杭州、苏州，期望行业填了互联网」，在补上本端点之前，
     * 4.2 的六个端点里没有任何写入路径，真实链路永远拿不到这两个值。
     *
     * <p>响应回显存下来的值：前端提交后要能确认「系统存的是我填的那个顺序」，
     * 不能靠自己本地状态臆测——AC-2 要求原样保留，回显是最直接的证据。
     *
     * <p>请求体整体可缺省（{@code required = false}）：未填写时按空数组存并 200 返回，
     * 对应边界行「意向城市或期望行业未填写时，对应字段返回空数组」，
     * 不把「还没填」当成参数错误。
     */
    @PutMapping("/profile/intent")
    public ResponseEntity<ApiResponse<StudentIntent>> saveIntent(
            @RequestHeader(value = StudentIdentity.HEADER, required = false) String studentHeader,
            @RequestBody(required = false) StudentIntent intent,
            HttpServletRequest request) {
        StudentIntent saved = service.saveIntent(StudentIdentity.resolve(studentHeader), intent);
        return ResponseEntity.ok(ApiResponse.ok(requestId(request), saved));
    }

    private String requestId(HttpServletRequest request) {
        Object id = request.getAttribute(RequestIdFilter.ATTR);
        return id == null ? null : id.toString();
    }
}
