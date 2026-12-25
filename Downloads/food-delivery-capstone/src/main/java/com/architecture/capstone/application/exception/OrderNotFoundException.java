package com.architecture.capstone.application.exception;

import java.util.UUID;

/** No FoodOrder with the requested id exists. Mapped to HTTP 404. */
public class OrderNotFoundException extends RuntimeException {
    public OrderNotFoundException(UUID orderId) {
        super("Food order " + orderId + " not found");
    }
}
