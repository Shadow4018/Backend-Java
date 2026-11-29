package com.java.tms.domain.dto;

/** Lab 9, business action 2: does a proposed translation follow the glossary? */
public record GlossaryCheckResponse(
        Integer translationId,
        String term,
        String expectedTranslation,
        String actualTranslation,
        boolean consistent) {
}
