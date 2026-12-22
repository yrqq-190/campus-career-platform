package com.campus.career.application.dto;

/**
 * 投递状态流转请求体：只接受英文编码 APPLIED / VIEWED / INTERVIEWING / CLOSED。
 */
public record UpdateApplicationStatusRequest(String status) {
}
