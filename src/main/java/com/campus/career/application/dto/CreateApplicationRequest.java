package com.campus.career.application.dto;

/**
 * 登记投递请求体。
 *
 * <p>{@code status} 可缺省（初始状态固定 APPLIED）；若传只接受英文编码 {@code APPLIED}，
 * 其余值由服务层转 400 INVALID_ARGUMENT。
 */
public record CreateApplicationRequest(String jobId, String status) {
}
