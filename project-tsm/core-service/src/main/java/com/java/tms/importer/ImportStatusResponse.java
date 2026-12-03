package com.java.tms.importer;

import java.time.LocalDateTime;

/**
 * Lab 11, task 10: state of one import run. Counters come from the Spring Batch step:
 * {@code read} rows read, {@code write} rows written (created + updated), {@code filter} unchanged rows left out,
 * {@code skip} invalid rows skipped (read + process + write).
 */
public record ImportStatusResponse(
        long executionId,
        String status,
        String exitCode,
        String fileName,
        String startedBy,
        LocalDateTime startTime,
        LocalDateTime endTime,
        long read,
        long write,
        long filter,
        long skip,
        long commits,
        String failureMessage) {
}
