package com.architecture.capstone.domain;

import com.architecture.capstone.domain.exception.IllegalOrderStateTransitionException;
import com.architecture.capstone.domain.model.OrderStatus;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class OrderStatusTest {

    @Test
    void happy_path_transitions_are_legal() {
        assertThat(OrderStatus.PLACED.transitionTo(OrderStatus.IN_KITCHEN)).isEqualTo(OrderStatus.IN_KITCHEN);
        assertThat(OrderStatus.IN_KITCHEN.canTransitionTo(OrderStatus.READY_FOR_PICKUP)).isTrue();
        assertThat(OrderStatus.READY_FOR_PICKUP.canTransitionTo(OrderStatus.PICKED_UP)).isTrue();
        assertThat(OrderStatus.PICKED_UP.canTransitionTo(OrderStatus.DELIVERED)).isTrue();
    }

    @Test
    void cannot_skip_or_go_back() {
        assertThatThrownBy(() -> OrderStatus.PLACED.transitionTo(OrderStatus.DELIVERED))
                .isInstanceOf(IllegalOrderStateTransitionException.class);
        assertThat(OrderStatus.READY_FOR_PICKUP.canTransitionTo(OrderStatus.IN_KITCHEN)).isFalse();
        assertThat(OrderStatus.READY_FOR_PICKUP.canTransitionTo(OrderStatus.CANCELLED)).isFalse();
    }

    @Test
    void delivered_and_cancelled_are_terminal() {
        assertThat(OrderStatus.DELIVERED.isTerminal()).isTrue();
        assertThat(OrderStatus.CANCELLED.isTerminal()).isTrue();
    }
}
