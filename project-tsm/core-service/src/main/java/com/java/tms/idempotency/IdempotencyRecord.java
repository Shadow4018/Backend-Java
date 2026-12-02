package com.java.tms.idempotency;

/** Lab 10: one row of {@code idempotency_keys}. {@code status} is IN_PROGRESS or COMPLETED. */
record IdempotencyRecord(String requestHash, String status, Integer responseStatus, String responseContentType,
                         String responseBody) {

    static final String IN_PROGRESS = "IN_PROGRESS";
    static final String COMPLETED = "COMPLETED";

    boolean isCompleted() {
        return COMPLETED.equals(status);
    }
}
