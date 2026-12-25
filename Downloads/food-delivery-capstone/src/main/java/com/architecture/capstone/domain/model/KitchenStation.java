package com.architecture.capstone.domain.model;

/**
 * Physical preparation station inside a restaurant kitchen.
 * Every order line is routed to exactly one station (Ubiquitous Language: "Kitchen Station").
 */
public enum KitchenStation {
    GRILL,
    FRYER,
    WOK,
    COLD_PREP,
    PASTRY,
    BEVERAGE
}
