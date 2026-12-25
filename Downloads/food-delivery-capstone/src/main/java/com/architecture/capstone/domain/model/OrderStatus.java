package com.architecture.capstone.domain.model;

import com.architecture.capstone.domain.exception.IllegalOrderStateTransitionException;

import java.util.Set;

/**
 * GoF <b>State</b> pattern (enum-based state machine).
 * Each state knows its own legal successor states, so transition rules live with the state
 * instead of being scattered across if/else chains in services.
 *
 * <pre>
 * PLACED -> IN_KITCHEN -> READY_FOR_PICKUP -> PICKED_UP -> DELIVERED
 *    \__________\__> CANCELLED
 * </pre>
 */
public enum OrderStatus {
    PLACED {
        @Override Set<OrderStatus> successors() { return Set.of(IN_KITCHEN, CANCELLED); }
    },
    IN_KITCHEN {
        @Override Set<OrderStatus> successors() { return Set.of(READY_FOR_PICKUP, CANCELLED); }
    },
    READY_FOR_PICKUP {
        @Override Set<OrderStatus> successors() { return Set.of(PICKED_UP); }
    },
    PICKED_UP {
        @Override Set<OrderStatus> successors() { return Set.of(DELIVERED); }
    },
    DELIVERED {
        @Override Set<OrderStatus> successors() { return Set.of(); }
    },
    CANCELLED {
        @Override Set<OrderStatus> successors() { return Set.of(); }
    };

    abstract Set<OrderStatus> successors();

    public boolean canTransitionTo(OrderStatus target) {
        return successors().contains(target);
    }

    /** Returns the target state or throws if the transition is illegal from this state. */
    public OrderStatus transitionTo(OrderStatus target) {
        if (!canTransitionTo(target)) {
            throw new IllegalOrderStateTransitionException(
                    "Illegal order state transition " + this + " -> " + target);
        }
        return target;
    }

    public boolean isTerminal() {
        return successors().isEmpty();
    }
}
