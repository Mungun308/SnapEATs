package com.architecture.capstone.domain.vo;

import com.architecture.capstone.domain.model.MenuCategory;

import java.util.Objects;

/** Snapshot of a catalog item at ordering time (price is frozen into the order). */
public record MenuItem(String sku, String name, MenuCategory category, Money unitPrice) {
    public MenuItem {
        if (sku == null || sku.isBlank()) throw new IllegalArgumentException("sku must not be blank");
        if (name == null || name.isBlank()) throw new IllegalArgumentException("name must not be blank");
        Objects.requireNonNull(category, "category must not be null");
        Objects.requireNonNull(unitPrice, "unitPrice must not be null");
    }
}
