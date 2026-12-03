package com.simplewiki.dto;

/**
 * 编辑者提交新词条请求体。
 */
public record SubmitArticleRequest(String title, String summary, String body, Long categoryId,
                                   String aliases, java.util.Map<String, String> basicInfo) {
}
