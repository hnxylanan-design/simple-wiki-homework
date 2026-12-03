package com.simplewiki.dto;

public record RevisionRequest(Long draftId, Integer baseVersion, String changeNote, boolean draft,
                              SubmitArticleRequest content) {
}
