package com.simplewiki.dto;

/**
 * 审核员驳回词条请求体。
 */
public record RejectArticleRequest(String reason) {
}
