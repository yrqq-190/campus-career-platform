package com.campus.career.mock;

import java.util.List;

/**
 * 还有题没答就来归档（4.5.3 失败表 409）。
 *
 * <p>单独一个异常类型而不是复用 {@link MockInterviewException}：契约要求这个 409
 * <b>返回未答题目列表</b>，而 {@code MockInterviewException} 只带状态码 + code + message，
 * 装不下列表。对照 M2 的 {@code QuizIncompleteException} + {@code QuizIncompleteResponse}，
 * 同样是把附加字段交给模块自己的 advice 输出。
 *
 * <p>不写归档、不改会话状态：抛异常的地方在聚合之前。
 */
public class MockInterviewIncompleteException extends RuntimeException {

    private final List<Integer> missingQuestionIds;

    public MockInterviewIncompleteException(List<Integer> missingQuestionIds) {
        super("仍有未作答题目：" + join(missingQuestionIds));
        this.missingQuestionIds = List.copyOf(missingQuestionIds);
    }

    public List<Integer> missingQuestionIds() {
        return missingQuestionIds;
    }

    private static String join(List<Integer> ids) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < ids.size(); i++) {
            if (i > 0) {
                sb.append('、');
            }
            sb.append(ids.get(i));
        }
        return sb.toString();
    }
}
