package com.architecture.capstone.application.dto;

import java.util.List;

/** Input of the "Place order" use case, independent of HTTP. */
public record PlaceOrderCommand(String customerId, Address address, List<Line> lines) {

    public record Address(String street, String district, double latitude, double longitude) {
    }

    public record Line(String sku, int quantity) {
    }
}
