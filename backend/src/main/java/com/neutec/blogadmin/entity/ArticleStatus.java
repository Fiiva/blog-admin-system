package com.neutec.blogadmin.entity;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

public enum ArticleStatus {
    DRAFT("draft"),
    PUBLISHED("published"),
    TAKEDOWN("takedown");

    private final String value;

    ArticleStatus(String value) {
        this.value = value;
    }

    @JsonValue
    public String getValue() {
        return value;
    }

    @JsonCreator
    public static ArticleStatus fromValue(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        for (ArticleStatus status : values()) {
            if (status.value.equalsIgnoreCase(raw.trim()) || status.name().equalsIgnoreCase(raw.trim())) {
                return status;
            }
        }
        throw new IllegalArgumentException("不支援的文章狀態: " + raw + "（僅支援 draft、published 或 takedown）");
    }
}
