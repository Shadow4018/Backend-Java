package com.java.tms.exception;

/** Lab 11: something the caller asked for does not exist (an import execution, an import file, an entity history) -> 404. */
public class ResourceNotFoundException extends RuntimeException {

    public ResourceNotFoundException(String message) {
        super(message);
    }
}
