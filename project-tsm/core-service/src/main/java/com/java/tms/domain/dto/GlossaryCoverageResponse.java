package com.java.tms.domain.dto;

import java.util.List;

/** Lab 9, business action 3: how many text keys of a project are covered by the glossary. */
public record GlossaryCoverageResponse(
        Integer projectId,
        int totalKeys,
        int coveredKeys,
        List<String> uncoveredKeyNames) {
}
