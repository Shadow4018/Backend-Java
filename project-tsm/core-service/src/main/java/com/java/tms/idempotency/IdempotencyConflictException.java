package com.java.tms.idempotency;

/** Lab 10: the same Idempotency-Key is still being processed by another request (answered with 409). */
class IdempotencyConflictException extends RuntimeException {

    IdempotencyConflictException(String message) {
        super(message);
    }
}
