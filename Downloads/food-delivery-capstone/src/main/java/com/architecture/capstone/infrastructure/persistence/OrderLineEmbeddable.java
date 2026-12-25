package com.architecture.capstone.infrastructure.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

import java.math.BigDecimal;
import java.util.UUID;

/** Persistence shape of an order line (row in table order_lines). */
@Embeddable
public class OrderLineEmbeddable {

    @Column(name = "line_id", nullable = false)
    private UUID lineId;
    @Column(nullable = false, length = 40)
    private String sku;
    @Column(nullable = false, length = 120)
    private String name;
    @Column(nullable = false, length = 30)
    private String category;
    @Column(name = "unit_price", nullable = false, precision = 14, scale = 2)
    private BigDecimal unitPrice;
    @Column(nullable = false, length = 3)
    private String currency;
    @Column(nullable = false)
    private int quantity;
    @Column(length = 20)
    private String station;
    @Column(name = "line_status", nullable = false, length = 20)
    private String status;

    protected OrderLineEmbeddable() {
    }

    public OrderLineEmbeddable(UUID lineId, String sku, String name, String category, BigDecimal unitPrice,
                               String currency, int quantity, String station, String status) {
        this.lineId = lineId;
        this.sku = sku;
        this.name = name;
        this.category = category;
        this.unitPrice = unitPrice;
        this.currency = currency;
        this.quantity = quantity;
        this.station = station;
        this.status = status;
    }

    public UUID getLineId() { return lineId; }
    public String getSku() { return sku; }
    public String getName() { return name; }
    public String getCategory() { return category; }
    public BigDecimal getUnitPrice() { return unitPrice; }
    public String getCurrency() { return currency; }
    public int getQuantity() { return quantity; }
    public String getStation() { return station; }
    public String getStatus() { return status; }
}
