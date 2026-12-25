package com.campus.career.dashboard;

/**
 * 看板分区状态，对应 spec/mvp2-scope.md §4.3 与 MVP2-M8-1。
 *
 * <p>{@code OK} / {@code EMPTY} 为稳定态；{@code FAILED} 带 {@code retryable = true}，
 * 单分区失败不影响其他分区（AC-7），不是 HTTP 错误。
 */
public enum SectionStatus {
    OK,
    EMPTY,
    FAILED
}
