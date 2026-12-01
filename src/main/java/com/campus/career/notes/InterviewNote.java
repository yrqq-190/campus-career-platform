package com.campus.career.notes;

import java.time.OffsetDateTime;

/**
 * 面经外链领域模型，字段对齐 docs/architecture.md §4.7 与骨架 T11 的 items 契约。
 *
 * <p>只承载外链与检索元数据，不含任何面经正文字段（NFR-4）。
 *
 * @param noteId       面经标识
 * @param url          原始发布页外链
 * @param source       来源标注，入库必填（AC-1）
 * @param position     岗位名称
 * @param direction    方向标签，取值对齐 M2 方向名
 * @param linkStatus   对外链接状态：OK / PENDING / INVALID
 * @param lastProbedAt 最近一次探测时间
 * @param nextProbeAt  下次探测排期
 * @param isDemo       演示数据标识（AC-5）
 */
public record InterviewNote(
        String noteId,
        String url,
        String source,
        String position,
        String direction,
        String linkStatus,
        OffsetDateTime lastProbedAt,
        OffsetDateTime nextProbeAt,
        boolean isDemo) {
}
