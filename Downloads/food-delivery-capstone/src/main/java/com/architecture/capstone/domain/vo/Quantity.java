package com.architecture.capstone.domain.vo;

/** Portion count for one order line; a kitchen accepts 1..20 portions of the same item per line. */
public record Quantity(int value) {
    public static final int MAX_PER_LINE = 20;

    public Quantity {
        if (value < 1 || value > MAX_PER_LINE) {
            throw new IllegalArgumentException("Quantity must be between 1 and " + MAX_PER_LINE);
        }
    }

    public static Quantity of(int value) {
        return new Quantity(value);
    }
}
