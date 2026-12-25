package com.architecture.capstone.infrastructure.messaging;

import com.architecture.capstone.domain.event.OrderRoutedToKitchenEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

/** Pushes new tickets to the Kitchen Display System screens of each station (simulated). */
@Component
class KitchenDisplayListener {

    private static final Logger log = LoggerFactory.getLogger(KitchenDisplayListener.class);

    @Async
    @TransactionalEventListener(fallbackExecution = true)
    public void on(OrderRoutedToKitchenEvent event) {
        event.ticketsPerStation().forEach((station, count) ->
                log.info("[KDS] {} new ticket(s) for station {} - order {}", count, station, event.orderId()));
    }
}
