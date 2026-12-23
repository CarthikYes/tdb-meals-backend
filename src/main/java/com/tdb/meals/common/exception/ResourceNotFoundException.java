package com.tdb.meals.common.exception;

/**
 * Thrown when a requested domain entity (centre, meal type, order) does not exist.
 */
public class ResourceNotFoundException extends RuntimeException {
    public ResourceNotFoundException(String message) {
        super(message);
    }
}
