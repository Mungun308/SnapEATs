package com.architecture.capstone.domain.vo;

/** Reference to a customer owned by the (external) Customer/Identity context. */
public record CustomerId(String value) {
    public CustomerId {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("CustomerId must not be blank");
        }
        value = value.strip();
    }
}
