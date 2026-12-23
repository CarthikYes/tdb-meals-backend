package com.tdb.meals.common.exception;

/**
 * Thrown when an operation violates a uniqueness or state conflict constraint.
 */
public class ConflictException extends RuntimeException {
    public ConflictException(String message) {
        super(message);
    }
}
