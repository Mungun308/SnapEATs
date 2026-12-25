package com.architecture.capstone.domain.exception;

/** Base type for all business rule violations raised by the pure domain model. */
public abstract class DomainException extends RuntimeException {
    protected DomainException(String message) {
        super(message);
    }
}
