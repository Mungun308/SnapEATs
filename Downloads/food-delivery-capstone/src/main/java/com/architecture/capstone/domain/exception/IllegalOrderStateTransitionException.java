package com.architecture.capstone.domain.exception;

/** The requested action conflicts with the current lifecycle state of the order. Mapped to HTTP 409. */
public class IllegalOrderStateTransitionException extends DomainException {
    public IllegalOrderStateTransitionException(String message) {
        super(message);
    }
}
