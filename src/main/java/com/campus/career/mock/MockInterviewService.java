package com.campus.career.mock;

import com.campus.career.mock.dto.ArchiveReportResponse;
import com.campus.career.mock.dto.QuestionView;
import com.campus.career.mock.dto.StartInterviewResponse;
import com.campus.career.mock.dto.SubmitAnswerResponse;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;
import org.springframework.stereotype.Service;

/**
 * M5 的业务层，对应 architecture 4.5.1（开始面试）与 4.5.2（单题作答评分）。
 *
 * <p>职责边界：JD 必填与长度判定、会话归属与状态判定、抽题、评分、记录作答都在这里；
 * Controller 只做路由与参数格式校验。
 *
 * <p><b>本类不实现 4.5.3（归档报告）</b>：AC-3 的归档幂等口径还要与 M8 看板对齐，
 * 属下一个任务；那一步只需在本类加一个 {@code report(...)}，不需要改现有两个方法。
 */
@Service
public class MockInterviewService {

    /** JD 最短长度。spec 边界表：粘贴文本过短（如 &lt;50 字）要提示「请粘贴更详细的岗位要求」。 */
    static final int MIN_JD_LENGTH = 50;

    private static final DateTimeFormatter SESSION_ID_TIME =
            DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss");

    /** 报告的四维，顺序即响应里 dimensionScores 的键顺序（契约示例：专业知识→逻辑表达→项目经验→岗位匹配度）。 */
    private static final String[] DIMENSIONS = {
            MockAnswerScorer.DIMENSION_PROFESSIONAL,
            MockAnswerScorer.DIMENSION_LOGIC,
            MockAnswerScorer.DIMENSION_EXPERIENCE,
            MockAnswerScorer.DIMENSION_MATCH
    };

    /** 各维度的改进建议，避免只会说「偏低」而说不出怎么改。 */
    private static final Map<String, String> ADVICE = Map.of(
            MockAnswerScorer.DIMENSION_PROFESSIONAL, "建议补充基础概念与原理性回答。",
            MockAnswerScorer.DIMENSION_LOGIC, "建议用 STAR 结构组织回答。",
            MockAnswerScorer.DIMENSION_EXPERIENCE, "建议按「背景-动作-结果」讲清一个完整项目。",
            MockAnswerScorer.DIMENSION_MATCH, "建议结合 JD 关键词说明自身匹配点。");

    private final MockInterviewRepository repository;
    private final MockQuestionBank questionBank;
    private final MockAnswerScorer scorer;

    /** 会话 ID 后三位自增，保证同一秒内多次开始面试也不重号（契约示例形如 {@code mi_20261112_001}）。 */
    private final AtomicInteger sequence = new AtomicInteger();

    public MockInterviewService(MockInterviewRepository repository,
                                MockQuestionBank questionBank,
                                MockAnswerScorer scorer) {
        this.repository = repository;
        this.questionBank = questionBank;
        this.scorer = scorer;
    }

    /**
     * 开始面试（4.5.1、AC-1、AC-4）。
     *
     * <p>M4（投递记录）尚未实现，无法按 {@code jobId} 回查岗位 JD，因此<b>无论是否传 jobId，
     * 都以 {@code jdText} 作为取题依据</b>——这正是 FR-1 的降级路径（「若无记录，支持用户手动粘贴 JD」）。
     * {@code jobId} 仍原样存进会话，等 M4 接上后改为「优先读投递记录、读不到再降级」，
     * 对外契约不变。
     */
    public StartInterviewResponse start(String studentId, String jobId, String jdText) {
        String effectiveJd = jdText == null ? "" : jdText.trim();
        if (effectiveJd.length() < MIN_JD_LENGTH) {
            throw MockInterviewException.jdRequired();
        }

        List<MockQuestion> questions = questionBank.draw(effectiveJd);
        MockInterviewSession session = new MockInterviewSession(
                nextSessionId(), studentId, blankToNull(jobId), effectiveJd, questions);
        repository.create(session);

        return new StartInterviewResponse(session.sessionId(), session.status(),
                session.totalQuestions(), QuestionView.of(questions.get(0)));
    }

    /**
     * 提交单题作答并评分（4.5.2、AC-2、AC-5）。
     *
     * <p>判定顺序固定为「会话存在 → 归属 → 状态 → 题号」，任何一步不过都不写数据：
     * 归属与存在性合并成同一个 404，是为了不向调用方暴露「这个 sessionId 存在但不属于你」。
     */
    public SubmitAnswerResponse answer(String studentId, String sessionId,
                                       int questionId, String answerText) {
        MockInterviewSession session = repository.find(sessionId)
                .orElseThrow(MockInterviewException::sessionNotFound);
        if (!session.studentId().equals(studentId)) {
            throw MockInterviewException.sessionNotFound();
        }
        if (!MockInterviewSession.STATUS_IN_PROGRESS.equals(session.status())) {
            throw MockInterviewException.sessionNotAnswerable();
        }
        MockQuestion question = session.question(questionId)
                .orElseThrow(MockInterviewException::sessionNotFound);

        MockAnswerScorer.MockScore score = scorer.score(question.dimension(), answerText);
        session.recordAnswer(question, answerText, score);
        repository.save(session);

        Optional<MockQuestion> next = session.nextUnanswered();
        return new SubmitAnswerResponse(questionId, score.score(), score.scoreStatus(),
                score.feedback(), next.isPresent(),
                next.map(QuestionView::of).orElse(null));
    }

    /**
     * 生成并归档最终报告（4.5.3、AC-3）。
     *
     * <p>判定顺序：会话存在 → 归属 → 是否已取消 → 是否答完 → 聚合。前三步不过都不写数据，
     * 第四步不过也不写归档（4.5.3 失败表要求「不写归档」并回未答题目列表）。
     *
     * <p><b>幂等</b>：{@link MockInterviewSession#moveTo} 只允许从 IN_PROGRESS 迁移，
     * 重复归档首次之后返回 false，但报告仍按现有作答重新聚合返回同一份结果。
     * 这样前端重试或用户刷新重放请求都不会报错，也不会产生第二份归档。
     *
     * <p><b>缺项口径</b>：某维度一道题都没作答时该维度记 0，并在 summary 里点名，
     * 与 AC-5「某维度未作答或关键词完全未命中记 0 分」一致。
     */
    public ArchiveReportResponse report(String studentId, String sessionId) {
        MockInterviewSession session = repository.find(sessionId)
                .orElseThrow(MockInterviewException::sessionNotFound);
        if (!session.studentId().equals(studentId)) {
            throw MockInterviewException.sessionNotFound();
        }
        if (MockInterviewSession.STATUS_CANCELLED.equals(session.status())) {
            throw MockInterviewException.sessionNotAnswerable();
        }

        List<Integer> unanswered = session.questions().stream()
                .filter(question -> session.findAnswer(question.questionId()).isEmpty())
                .map(MockQuestion::questionId)
                .toList();
        if (!unanswered.isEmpty()) {
            throw new MockInterviewIncompleteException(unanswered);
        }

        Map<String, Integer> dimensionScores = aggregate(session);
        int totalScore = (int) Math.round(
                dimensionScores.values().stream().mapToInt(Integer::intValue).average().orElse(0));
        String summary = summarize(dimensionScores, session);

        session.moveTo(MockInterviewSession.STATUS_ARCHIVED);
        repository.save(session);

        return new ArchiveReportResponse(session.sessionId(), session.status(), totalScore,
                dimensionScores, summary, OffsetDateTime.now());
    }

    /** 四维分数：同维度各题得分取平均，四舍五入；该维度无作答记 0。 */
    private Map<String, Integer> aggregate(MockInterviewSession session) {
        Map<String, List<Integer>> byDimension = new LinkedHashMap<>();
        for (String dimension : DIMENSIONS) {
            byDimension.put(dimension, new ArrayList<>());
        }
        for (MockQuestion question : session.questions()) {
            session.findAnswer(question.questionId())
                    .ifPresent(answer -> byDimension
                            .computeIfAbsent(question.dimension(), key -> new ArrayList<>())
                            .add(answer.score()));
        }
        Map<String, Integer> result = new LinkedHashMap<>();
        for (String dimension : DIMENSIONS) {
            List<Integer> scores = byDimension.getOrDefault(dimension, List.of());
            int value = scores.isEmpty() ? 0
                    : (int) Math.round(scores.stream().mapToInt(Integer::intValue).average().orElse(0));
            result.put(dimension, value);
        }
        return result;
    }

    /**
     * 评价文案：优先点名缺项维度，否则点名最低维度并给一条改进建议。
     *
     * <p>契约示例正是「逻辑表达维度偏弱，建议用 STAR 结构组织回答」，所以文案结构固定为
     * 「某维度 + 偏弱/未作答 + 建议」，不去堆总分结论——总分已经由 totalScore 表达。
     */
    private String summarize(Map<String, Integer> dimensionScores, MockInterviewSession session) {
        for (String dimension : DIMENSIONS) {
            boolean answered = session.questions().stream()
                    .filter(question -> dimension.equals(question.dimension()))
                    .anyMatch(question -> session.findAnswer(question.questionId()).isPresent());
            if (!answered) {
                return dimension + "维度未作答，该维度能力有待提升。";
            }
        }
        String weakest = DIMENSIONS[0];
        for (String dimension : DIMENSIONS) {
            if (dimensionScores.get(dimension) < dimensionScores.get(weakest)) {
                weakest = dimension;
            }
        }
        return weakest + "维度相对偏弱，" + ADVICE.getOrDefault(weakest, "建议针对该维度多做练习。");
    }

    private String nextSessionId() {
        return "mi_" + LocalDateTime.now().format(SESSION_ID_TIME)
                + "_" + String.format("%03d", sequence.incrementAndGet());
    }

    private String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
