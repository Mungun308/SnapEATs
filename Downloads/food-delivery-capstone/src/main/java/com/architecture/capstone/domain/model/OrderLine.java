package com.architecture.capstone.domain.model;

import com.architecture.capstone.domain.exception.IllegalOrderStateTransitionException;
import com.architecture.capstone.domain.vo.MenuItem;
import com.architecture.capstone.domain.vo.Money;
import com.architecture.capstone.domain.vo.OrderLineId;
import com.architecture.capstone.domain.vo.Quantity;

import java.util.Objects;

/**
 * Entity inside the FoodOrder aggregate ("Kitchen Ticket"). Its mutators are package-private:
 * only the aggregate root may change a line, so invariants are always checked at the root.
 */
public final class OrderLine {

    private final OrderLineId id;
    private final MenuItem item;
    private final Quantity quantity;
    private KitchenStation station;
    private LineStatus status;

    OrderLine(OrderLineId id, MenuItem item, Quantity quantity, KitchenStation station, LineStatus status) {
        this.id = Objects.requireNonNull(id);
        this.item = Objects.requireNonNull(item);
        this.quantity = Objects.requireNonNull(quantity);
        this.station = station;
        this.status = Objects.requireNonNull(status);
    }

    static OrderLine newLine(MenuItem item, Quantity quantity) {
        return new OrderLine(OrderLineId.newId(), item, quantity, null, LineStatus.QUEUED);
    }

    /** Reconstitution from persistence only. */
    public static OrderLine rehydrate(OrderLineId id, MenuItem item, Quantity quantity,
                                      KitchenStation station, LineStatus status) {
        return new OrderLine(id, item, quantity, station, status);
    }

    void assignStation(KitchenStation target) {
        if (station != null) {
            throw new IllegalOrderStateTransitionException("Line " + id.value() + " is already routed to " + station);
        }
        this.station = Objects.requireNonNull(target);
    }

    void markPrepared() {
        if (station == null) {
            throw new IllegalOrderStateTransitionException("Line " + id.value() + " has not been routed to a station");
        }
        if (status == LineStatus.PREPARED) {
            throw new IllegalOrderStateTransitionException("Line " + id.value() + " is already prepared");
        }
        this.status = LineStatus.PREPARED;
    }

    public Money lineTotal() {
        return item.unitPrice().times(quantity.value());
    }

    public boolean isPrepared() {
        return status == LineStatus.PREPARED;
    }

    public OrderLineId id() { return id; }
    public MenuItem item() { return item; }
    public Quantity quantity() { return quantity; }
    public KitchenStation station() { return station; }
    public LineStatus status() { return status; }
}
