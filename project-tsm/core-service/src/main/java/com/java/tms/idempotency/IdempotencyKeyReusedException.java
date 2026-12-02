package com.java.tms.idempotency;

/** Lab 10: the same Idempotency-Key was sent with a DIFFERENT request (answered with 422). */
class IdempotencyKeyReusedException extends RuntimeException {

    IdempotencyKeyReusedException(String message) {
        super(message);
    }
}
