package com.architecture.capstone.domain.vo;

import java.util.Objects;
import java.util.UUID;

/** Local identity of an OrderLine inside the FoodOrder aggregate. */
public record OrderLineId(UUID value) {
    public OrderLineId {
        Objects.requireNonNull(value, "OrderLineId value must not be null");
    }

    public static OrderLineId newId() {
        return new OrderLineId(UUID.randomUUID());
    }

    public static OrderLineId of(UUID value) {
        return new OrderLineId(value);
    }
}
