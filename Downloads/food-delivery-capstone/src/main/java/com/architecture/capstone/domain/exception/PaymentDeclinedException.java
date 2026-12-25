package com.architecture.capstone.domain.exception;

/** The payment provider refused the charge (business decline, not an outage). Mapped to HTTP 402. */
public class PaymentDeclinedException extends DomainException {
    public PaymentDeclinedException(String message) {
        super(message);
    }
}
