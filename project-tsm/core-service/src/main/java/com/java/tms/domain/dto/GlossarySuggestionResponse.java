package com.java.tms.domain.dto;

/** Lab 9, business action 1: what the glossary suggests for a text key. */
public record GlossarySuggestionResponse(
        Integer textKeyId,
        String keyName,
        String sourceText,
        String suggestedTranslation,
        String description) {
}
