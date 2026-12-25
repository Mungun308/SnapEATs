package com.architecture.capstone.domain.model;

/** Outcome of the payment authorization as seen by the core domain (translated by the ACL). */
public enum PaymentStatus {
    NOT_ATTEMPTED,
    AUTHORIZED,
    /** Gateway unavailable: the circuit breaker fallback queued the charge for later capture. */
    DEFERRED_PENDING
}
