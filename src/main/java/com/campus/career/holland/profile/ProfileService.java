package com.campus.career.holland.profile;

import com.campus.career.common.BusinessException;
import com.campus.career.common.ErrorCode;
import com.campus.career.common.StudentNotFoundException;
import com.campus.career.holland.HollandScorer;
import com.campus.career.holland.QuizRepository;
import com.campus.career.holland.profile.dto.ProfileView;
import java.util.Optional;
import org.springframework.stereotype.Service;

/**
 * 画像生成的编排层，对应 architecture 4.2.3 的 profile 部分、4.2.4 与 4.2.5。
 *
 * <p>只做「取三类输入 → 交给合成器 → 存回」的串联，规则本身在 {@link ProfileSynthesizer}。
 *
 * <h2>三类输入</h2>
 * <ol>
 *   <li>问卷作答（通过 {@link QuizRepository} 的题号映射重新计分，同时拿到可追溯明细）
 *   <li>已确认档案（{@link ResumeProfileSource}）
 *   <li>求职意向（{@link StudentIntentRepository}）
 * </ol>
 * 后两类目前都是内存占位，见各自接口的说明。
 */
@Service
public class ProfileService {

    private final QuizRepository quizRepository;
    private final ResumeProfileSource resumeProfileSource;
    private final StudentIntentRepository intentRepository;
    private final ProfileRepository profileRepository;
    private final ProfileSynthesizer synthesizer;

    public ProfileService(QuizRepository quizRepository,
                          ResumeProfileSource resumeProfileSource,
                          StudentIntentRepository intentRepository,
                          ProfileRepository profileRepository,
                          ProfileSynthesizer synthesizer) {
        this.quizRepository = quizRepository;
        this.resumeProfileSource = resumeProfileSource;
        this.intentRepository = intentRepository;
        this.profileRepository = profileRepository;
        this.synthesizer = synthesizer;
    }

    /**
     * 读取当前画像；尚未生成时为空，由上层转成 {@code "data": null}（4.2.4，空态不是错误）。
     *
     * <p>先判学号存在：{@code find} 返回空有两种成因，学号不存在应当 404，
     * 学号存在但没生成画像才是 200 加 {@code data: null}。两种情形前端处理完全不同，
     * 混成一个「空」会让前端把「学号填错」当成本地还没出结果。
     *
     * @throws StudentNotFoundException 请求头学号在 {@code student} 表查不到
     */
    public Optional<ProfileView> current(String studentId) {
        requireStudent(studentId);
        return profileRepository.find(studentId);
    }

    /**
     * 保存学生的求职意向（architecture 4.2.7，AC-2 的 Given 来源）。
     *
     * <p>AC-2 的 Given 写着「意向城市填了杭州、苏州，期望行业填了互联网」，但 4.2 原有六个端点
     * 里没有任何写入路径，真实链路永远只能拿到 {@link StudentIntent#empty()}。本方法补上入口。
     *
     * <p><b>不做归一化</b>：{@link StudentIntent} 的紧凑构造器只把 null 转成空数组，
     * 不去重、不排序、不裁空白，学生填什么就存什么（AC-2 要求「原样保留」）。
     *
     * <p><b>不设数量上限</b>：契约没有规定上限，自造一个 422 分支等于给 M2 加第 4 个业务码，
     * 与「能不加新码就不加」的口径冲突。
     *
     * <p>写入不触发重算：画像什么时候读这些值，由 4.2.3（提交）与 4.2.5（重新生成）决定，
     * 避免一次 PUT 隐式改写已生成的画像。
     *
     * @param intent 请求体；为 null 或字段为 null 时按空数组存，不报错（边界行：未填写返回空数组）
     * @throws StudentNotFoundException 请求头学号在 {@code student} 表查不到
     */
    public StudentIntent saveIntent(String studentId, StudentIntent intent) {
        requireStudent(studentId);
        StudentIntent saved = intent == null ? StudentIntent.empty() : intent;
        intentRepository.save(studentId, saved);
        return saved;
    }

    /**
     * 校验学号在 {@code student} 表里存在，不存在就抛 {@link StudentNotFoundException}。
     *
     * <p>三条取数路径（读画像、重新生成、提交后生成）都以它开头，避免各写一遍。
     */
    private void requireStudent(String studentId) {
        if (!profileRepository.studentExists(studentId)) {
            throw new StudentNotFoundException(studentId);
        }
    }

    /**
     * 重新生成画像（4.2.5、US-3、AC-3）。
     *
     * <p>问卷没提交就要求生成画像，按边界行 8 返回 422 与 {@code QUIZ_INCOMPLETE}。
     * 这里用通用业务异常而不是 {@code QuizIncompleteException}：那个异常带「未答题号」，
     * 而本场景并不缺题，是根本没提交过，硬套会返回一个语义不对的空 {@code missing} 数组。
     */
    public ProfileView regenerate(String studentId) {
        // 先判学号：学号不存在时「问卷没提交」是个误导性的 422，真实原因是查不到这个学生
        requireStudent(studentId);
        if (!quizRepository.isSubmitted(studentId)) {
            throw new BusinessException(ErrorCode.QUIZ_INCOMPLETE,
                    "问卷尚未提交，无法生成画像");
        }
        return generate(studentId);
    }

    /**
     * 重新计分并生成画像。
     *
     * <p>重新计分而不是复用库里的分数，是为了同时拿到 trace —— AC-8 的追溯校验需要它，
     * 而分数本身只是 trace 的汇总结果，重新算一遍比多存一份明细更省事，
     * 也避免两份数据日后走岔。
     */
    public ProfileView generate(String studentId) {
        HollandScorer.Result result = HollandScorer.score(quizRepository.findAnswers(studentId));
        return generateFrom(studentId, result);
    }

    /**
     * 用已算好的计分结果生成画像，供提交链路复用，避免同一个请求里算两遍。
     *
     * <p>写入用 {@link ProfileRepository#replace}，整体替换旧画像（AC-3、FR-7）。
     */
    public ProfileView generateFrom(String studentId, HollandScorer.Result result) {
        ProfileView profile = synthesizer.synthesize(
                result,
                resumeProfileSource.findConfirmed(studentId),
                intentRepository.find(studentId));
        profileRepository.replace(studentId, profile, result.scores());
        return profile;
    }
}
