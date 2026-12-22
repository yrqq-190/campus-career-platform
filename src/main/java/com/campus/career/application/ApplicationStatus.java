package com.campus.career.application;

import java.util.Optional;

/**
 * M4 投递状态枚举，编码与 {@code spec/mvp2-scope.md} §4.1 一致。
 *
 * <p>存储用英文编码、展示用中文；中文只进 message 与前端。
 */
public enum ApplicationStatus {

    /** 已投递 */
    APPLIED,
    /** 已查看 */
    VIEWED,
    /** 已约面 */
    INTERVIEWING,
    /** 已结束（终态） */
    CLOSED;

    /** 严格按编码解析；未知值返回空，由调用方转 400 INVALID_ARGUMENT。 */
    public static Optional<ApplicationStatus> fromCode(String code) {
        if (code == null || code.isBlank()) {
            return Optional.empty();
        }
        String normalized = code.trim();
        for (ApplicationStatus status : values()) {
            if (status.name().equals(normalized)) {
                return Optional.of(status);
            }
        }
        return Optional.empty();
    }

    /**
     * 是否允许从当前状态流转到 {@code target}。
     *
     * <p>规则来自 spec §4.1：
     * APPLIED → VIEWED / INTERVIEWING / CLOSED；
     * VIEWED → INTERVIEWING / CLOSED；
     * INTERVIEWING → CLOSED；
     * CLOSED 为终态。同态也不算合法流转。
     */
    public boolean canTransitionTo(ApplicationStatus target) {
        if (target == null || target == this) {
            return false;
        }
        return switch (this) {
            case APPLIED -> target == VIEWED || target == INTERVIEWING || target == CLOSED;
            case VIEWED -> target == INTERVIEWING || target == CLOSED;
            case INTERVIEWING -> target == CLOSED;
            case CLOSED -> false;
        };
    }
}
