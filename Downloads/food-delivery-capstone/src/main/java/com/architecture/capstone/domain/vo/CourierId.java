package com.architecture.capstone.domain.vo;

/** Reference to a courier owned by the Courier Dispatch context. */
public record CourierId(String value) {
    public CourierId {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("CourierId must not be blank");
        }
        value = value.strip();
    }
}
