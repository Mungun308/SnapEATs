package com.architecture.capstone.infrastructure.messaging;

import com.architecture.capstone.domain.event.OrderCancelledEvent;
import com.architecture.capstone.domain.event.OrderReadyForPickupEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Downstream consumer belonging to the supporting Courier Dispatch context.
 * Runs asynchronously, so a slow dispatch algorithm never delays the cook's HTTP response.
 */
@Component
class CourierDispatchListener {

    private static final Logger log = LoggerFactory.getLogger(CourierDispatchListener.class);

    @Async
    @TransactionalEventListener(fallbackExecution = true)
    public void on(OrderReadyForPickupEvent event) {
        var a = event.deliveryAddress();
        log.info("[DISPATCH] Order {} ready - requesting nearest courier for {} ({}, {})",
                event.orderId(), a.district(), a.latitude(), a.longitude());
    }

    @Async
    @TransactionalEventListener(fallbackExecution = true)
    public void on(OrderCancelledEvent event) {
        log.info("[DISPATCH] Order {} cancelled - releasing any reserved courier", event.orderId());
    }
}
