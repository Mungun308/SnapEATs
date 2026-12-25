package com.architecture.capstone.domain.exception;

/** The order request itself violates a business rule (e.g. below minimum basket). Mapped to HTTP 400. */
public class InvalidOrderException extends DomainException {
    public InvalidOrderException(String message) {
        super(message);
    }
}
