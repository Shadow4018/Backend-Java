package com.java.tms.importer;

/** Body of {@code 202 Accepted}: the id to poll at {@code GET /api/imports/{executionId}}. */
public record ImportStartResponse(long executionId, String status) {
}
