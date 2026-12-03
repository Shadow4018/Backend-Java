package com.java.tms.importer;

import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.net.URI;

/**
 * Lab 11, task 10: REST entry points of the CSV import. Both are ADMIN-only (see SecurityConfig).
 */
@RestController
@RequestMapping("/api/imports")
@RequiredArgsConstructor
public class ImportController {

    private final ImportService importService;

    /**
     * Starts the import of {@code file} (a plain file name inside the import directory) and answers at once with
     * {@code 202 Accepted}, the execution id and a {@code Location} header of the status resource.
     */
    @PostMapping("/text-keys")
    public ResponseEntity<ImportStartResponse> start(@RequestParam("file") String file,
                                                     @RequestParam(value = "force", defaultValue = "false") boolean force) {
        ImportStartResponse response = importService.start(file, force);
        return ResponseEntity.accepted()
                .location(URI.create("/api/imports/" + response.executionId()))
                .body(response);
    }

    @GetMapping("/{executionId}")
    public ImportStatusResponse status(@PathVariable long executionId) {
        return importService.status(executionId);
    }
}
