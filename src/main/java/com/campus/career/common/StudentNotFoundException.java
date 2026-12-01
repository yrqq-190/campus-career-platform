package com.campus.career.common;

/**
 * 请求头里的学生标识在 {@code student} 表查不到对应学号。
 *
 * <p>对应 {@code docs/architecture.md} 第 4 章通用约定：各模块统一返回 {@code 404}，
 * {@code code} 为 {@code "NOT_FOUND"}，不新增 {@code STUDENT_NOT_FOUND} 之类的业务码（#161）。
 *
 * <p>为什么是 404 而不是 401：MVP1 没有登录态，{@code spec/mvp1-scope.md} 第 31 行写明账号体系属 MVP2；
 * 回 401 会让前端误判成「登录过期」去跳登录页，而真实原因是这个学号不在演示数据里。
 *
 * <p>为什么不叫 {@code StudentNotFoundException} 放业务包：M1、M2、M3 都要用同一个异常与同一条兜底，
 * 放 {@code common} 才能让一条 advice 收口，不用每个模块各写一份。
 *
 * <p>继承 {@link RuntimeException} 而不是 {@link BusinessException}：后者绑定 {@link ErrorCode} 枚举，
 * 而本次口径明确不新增枚举值，{@code code} 直接回 HTTP 状态名。
 */
public class StudentNotFoundException extends RuntimeException {

    private final String studentId;

    public StudentNotFoundException(String studentId) {
        super("学生标识不存在：" + studentId + "（请求头 " + StudentIdentity.HEADER + " 的值需与 db/seed.sql 里的学号一致）");
        this.studentId = studentId;
    }

    public String studentId() {
        return studentId;
    }
}
