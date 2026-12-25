package com.architecture.capstone.infrastructure.presentation.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Body for POST /api/v1/orders/{id}/pickup. */
public record HandOverRequest(@Schema(example = "courier-77") @NotBlank @Size(max = 64) String courierId) {
}
