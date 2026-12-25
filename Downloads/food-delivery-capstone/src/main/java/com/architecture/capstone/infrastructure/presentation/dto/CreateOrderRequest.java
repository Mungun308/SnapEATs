package com.architecture.capstone.infrastructure.presentation.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

/** HTTP request body for POST /api/v1/orders (syntactic validation only; business rules live in the domain). */
@Schema(description = "Place a food order")
public record CreateOrderRequest(
        @Schema(example = "cust-1001") @NotBlank @Size(max = 64) String customerId,
        @NotNull @Valid DeliveryAddressRequest deliveryAddress,
        @NotEmpty @Size(max = 20) List<@Valid OrderLineRequest> lines) {

    @Schema(description = "Delivery address")
    public record DeliveryAddressRequest(
            @Schema(example = "Peace Avenue 17, apt 45") @NotBlank @Size(max = 255) String street,
            @Schema(example = "Sukhbaatar") @NotBlank @Size(max = 80) String district,
            @Schema(example = "47.9185") @DecimalMin("-90") @DecimalMax("90") double latitude,
            @Schema(example = "106.9176") @DecimalMin("-180") @DecimalMax("180") double longitude) {
    }

    @Schema(description = "One menu item and its quantity")
    public record OrderLineRequest(
            @Schema(example = "BRG-001") @NotBlank String sku,
            @Schema(example = "1") @Min(1) @Max(20) int quantity) {
    }
}
