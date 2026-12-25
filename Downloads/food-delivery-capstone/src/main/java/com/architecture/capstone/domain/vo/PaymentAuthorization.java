package com.architecture.capstone.domain.vo;

import com.architecture.capstone.domain.model.PaymentStatus;

import java.util.Objects;

/** Result of asking the payment gateway to authorize the order total (core-domain language). */
public record PaymentAuthorization(String reference, PaymentStatus status, String message) {
    public PaymentAuthorization {
        Objects.requireNonNull(status, "status must not be null");
    }

    public static PaymentAuthorization notAttempted() {
        return new PaymentAuthorization(null, PaymentStatus.NOT_ATTEMPTED, null);
    }
}
