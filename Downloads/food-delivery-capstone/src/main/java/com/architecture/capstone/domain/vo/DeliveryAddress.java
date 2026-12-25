package com.architecture.capstone.domain.vo;

/** Where the courier must deliver the food. Coordinates are validated WGS84 values. */
public record DeliveryAddress(String street, String district, double latitude, double longitude) {
    public DeliveryAddress {
        if (street == null || street.isBlank()) throw new IllegalArgumentException("street must not be blank");
        if (district == null || district.isBlank()) throw new IllegalArgumentException("district must not be blank");
        if (latitude < -90 || latitude > 90) throw new IllegalArgumentException("latitude out of range");
        if (longitude < -180 || longitude > 180) throw new IllegalArgumentException("longitude out of range");
        street = street.strip();
        district = district.strip();
    }
}
