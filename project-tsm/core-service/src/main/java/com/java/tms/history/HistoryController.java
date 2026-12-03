package com.java.tms.history;

import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Lab 11, task 5: {@code GET /api/history/{projects|text-keys|translations}/{id}} - every version of the entity,
 * who changed it and when. ADMIN-only (SecurityConfig).
 */
@RestController
@RequestMapping("/api/history")
@RequiredArgsConstructor
public class HistoryController {

    private final AuditHistoryService historyService;

    @GetMapping("/{entity}/{id}")
    public List<RevisionResponse> history(@PathVariable String entity, @PathVariable Integer id) {
        return historyService.history(entity, id);
    }
}
