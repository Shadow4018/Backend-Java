package com.java.tms.controller;

import com.java.tms.domain.dto.GlossaryCheckResponse;
import com.java.tms.domain.dto.GlossaryCoverageResponse;
import com.java.tms.domain.dto.GlossarySuggestionResponse;
import com.java.tms.service.GlossaryInsightService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Lab 9: the three business actions that need data from the glossary service. Read-only, so they follow the
 * existing rule "GET /api/** is public". A missing term is answered with 404, an unreachable glossary with
 * 503 - by {@code GlobalExceptionHandler}, not here.
 */
@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class GlossaryInsightController {

    private final GlossaryInsightService glossaryInsightService;

    @GetMapping("/text-keys/{textKeyId}/glossary-suggestion")
    public GlossarySuggestionResponse suggestion(@PathVariable Integer textKeyId) {
        return glossaryInsightService.suggestFor(textKeyId);
    }

    @GetMapping("/translations/{translationId}/glossary-check")
    public GlossaryCheckResponse check(@PathVariable Integer translationId) {
        return glossaryInsightService.checkTranslation(translationId);
    }

    @GetMapping("/projects/{projectId}/glossary-coverage")
    public GlossaryCoverageResponse coverage(@PathVariable Integer projectId) {
        return glossaryInsightService.coverage(projectId);
    }
}
