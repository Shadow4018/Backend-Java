package com.java.tms.exception;

/** Lab 11: the request is valid but clashes with the current state (e.g. the file was already imported) -> 409. */
public class ConflictException extends RuntimeException {

    public ConflictException(String message) {
        super(message);
    }
}
