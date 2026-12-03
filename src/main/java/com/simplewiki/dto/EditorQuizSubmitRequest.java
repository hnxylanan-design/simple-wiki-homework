package com.simplewiki.dto;

import java.util.Map;

public record EditorQuizSubmitRequest(Long attemptId, Map<Long, String> answers) {
}
