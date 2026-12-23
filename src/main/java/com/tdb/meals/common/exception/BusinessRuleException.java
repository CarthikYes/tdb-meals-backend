package com.tdb.meals.common.exception;

/**
 * Thrown when a request is structurally valid but violates a business invariant
 * (for example ordering an inactive meal type or a past meal date).
 */
public class BusinessRuleException extends RuntimeException {
    public BusinessRuleException(String message) {
        super(message);
    }
}
