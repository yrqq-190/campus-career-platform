package com.campus.career.notes;

import java.time.OffsetDateTime;

/**
 * 面经外链领域模型，字段对齐 docs/architecture.md §4.7 与 spec/mvp2-scope.md。
 *
 * <p>只承载外链与检索元数据，不含任何面经正文字段（NFR-4）。
 * {@code studentId} 为收录人（外部学号）；跨学生可发布同一链接，重复仅在同学生内拦截
 * （{@code uk_note_student_url(student_id, source_url)}）。
 *
 * @param noteId       面经标识
 * @param studentId    收录人外部标识（MVP1 预置样例为 null）
 * @param url          原始发布页外链
 * @param source       来源标注
 * @param company      公司名称（M7-1 元信息）
 * @param position     岗位名称
 * @param direction    方向标签，取值对齐 M2 方向名
 * @param linkStatus   对外链接状态：OK / PENDING / INVALID
 * @param lastProbedAt 最近一次探测时间
 * @param nextProbeAt  下次探测排期
 * @param isDemo       演示数据标识（AC-5）
 */
public record InterviewNote(
        String noteId,
        String studentId,
        String url,
        String source,
        String company,
        String position,
        String direction,
        String linkStatus,
        OffsetDateTime lastProbedAt,
        OffsetDateTime nextProbeAt,
        boolean isDemo) {

    /** 兼容 MVP1 预置样例与既有测试的 9 参构造（无收录人 / 公司字段）。 */
    public InterviewNote(String noteId,
                         String url,
                         String source,
                         String position,
                         String direction,
                         String linkStatus,
                         OffsetDateTime lastProbedAt,
                         OffsetDateTime nextProbeAt,
                         boolean isDemo) {
        this(noteId, null, url, source, null, position, direction, linkStatus,
                lastProbedAt, nextProbeAt, isDemo);
    }
}
