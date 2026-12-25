package com.architecture.capstone.infrastructure.persistence;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * JPA persistence model. Deliberately separate from the domain FoodOrder (ADR-0002): the domain
 * stays free of jakarta.persistence annotations; this class may change with the schema freely.
 */
@Entity
@Table(name = "food_orders")
public class FoodOrderJpaEntity {

    @Id
    private UUID id;
    @Column(name = "customer_id", nullable = false, length = 64)
    private String customerId;
    @Column(nullable = false)
    private String street;
    @Column(nullable = false, length = 80)
    private String district;
    @Column(nullable = false)
    private double latitude;
    @Column(nullable = false)
    private double longitude;
    @Column(nullable = false, length = 20)
    private String status;
    @Column(name = "payment_status", nullable = false, length = 20)
    private String paymentStatus;
    @Column(name = "payment_reference", length = 80)
    private String paymentReference;
    @Column(name = "payment_message")
    private String paymentMessage;
    @Column(name = "courier_id", length = 64)
    private String courierId;
    @Column(name = "placed_at", nullable = false)
    private Instant placedAt;

    /** Optimistic locking: two cooks bumping the same order concurrently -> one gets HTTP 409. */
    @Version
    private Long version;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "order_lines", joinColumns = @JoinColumn(name = "order_id"))
    @OrderColumn(name = "line_position")
    private List<OrderLineEmbeddable> lines = new ArrayList<>();

    protected FoodOrderJpaEntity() {
    }

    public FoodOrderJpaEntity(UUID id, String customerId, String street, String district, double latitude,
                              double longitude, String status, String paymentStatus, String paymentReference,
                              String paymentMessage, String courierId, Instant placedAt, Long version,
                              List<OrderLineEmbeddable> lines) {
        this.id = id;
        this.customerId = customerId;
        this.street = street;
        this.district = district;
        this.latitude = latitude;
        this.longitude = longitude;
        this.status = status;
        this.paymentStatus = paymentStatus;
        this.paymentReference = paymentReference;
        this.paymentMessage = paymentMessage;
        this.courierId = courierId;
        this.placedAt = placedAt;
        this.version = version;
        this.lines = new ArrayList<>(lines);
    }

    public UUID getId() { return id; }
    public String getCustomerId() { return customerId; }
    public String getStreet() { return street; }
    public String getDistrict() { return district; }
    public double getLatitude() { return latitude; }
    public double getLongitude() { return longitude; }
    public String getStatus() { return status; }
    public String getPaymentStatus() { return paymentStatus; }
    public String getPaymentReference() { return paymentReference; }
    public String getPaymentMessage() { return paymentMessage; }
    public String getCourierId() { return courierId; }
    public Instant getPlacedAt() { return placedAt; }
    public Long getVersion() { return version; }
    public List<OrderLineEmbeddable> getLines() { return lines; }
}
