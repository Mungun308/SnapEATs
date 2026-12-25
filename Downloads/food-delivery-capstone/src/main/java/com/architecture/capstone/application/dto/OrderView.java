package com.architecture.capstone.application.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** Read model returned to adapters (REST). Contains no domain types. */
public record OrderView(UUID orderId, String customerId, String status, String paymentStatus,
                        String paymentReference, String courierId, String currency, BigDecimal subtotal,
                        BigDecimal deliveryFee, BigDecimal total, Instant placedAt, List<OrderLineView> lines) {

    public record OrderLineView(UUID lineId, String sku, String name, String category, int quantity,
                                BigDecimal lineTotal, String station, String status) {
    }
}
