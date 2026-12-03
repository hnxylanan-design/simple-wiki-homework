package com.simplewiki.dto;

public record CategoryCreateRequest(String name, Integer sortOrder, Long parentId) {
}
