package com.architecture.capstone.domain.exception;

/** The referenced order line does not belong to this order. Mapped to HTTP 404. */
public class OrderLineNotFoundException extends DomainException {
    public OrderLineNotFoundException(String message) {
        super(message);
    }
}
