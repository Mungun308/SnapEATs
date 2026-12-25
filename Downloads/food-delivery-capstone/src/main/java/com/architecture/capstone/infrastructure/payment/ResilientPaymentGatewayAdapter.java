package com.architecture.capstone.infrastructure.payment;

import com.architecture.capstone.domain.exception.PaymentDeclinedException;
import com.architecture.capstone.domain.model.PaymentStatus;
import com.architecture.capstone.domain.port.PaymentPort;
import com.architecture.capstone.domain.vo.CustomerId;
import com.architecture.capstone.domain.vo.Money;
import com.architecture.capstone.domain.vo.OrderId;
import com.architecture.capstone.domain.vo.PaymentAuthorization;
import com.architecture.capstone.infrastructure.payment.ExternalPaymentGatewayClient.PaymentGatewayUnavailableException;
import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * GoF <b>Adapter</b> + Anti-Corruption Layer + Resilience4j <b>Circuit Breaker</b>.
 *
 * <ul>
 *   <li>Adapts the vendor client ({@code charge(String,String,long,String)} returning response codes)
 *       to the domain's {@link PaymentPort} ({@code authorize(OrderId,CustomerId,Money)}).</li>
 *   <li>When the gateway keeps failing, the breaker OPENs and calls short-circuit to
 *       {@link #deferPayment} in microseconds: the order is still accepted and cooked, payment is
 *       captured later (DEFERRED_PENDING). Hungry customers are not blocked by a bank outage.</li>
 * </ul>
 */
@Component
public class ResilientPaymentGatewayAdapter implements PaymentPort {

    static final String BREAKER = "paymentGateway";
    private static final Logger log = LoggerFactory.getLogger(ResilientPaymentGatewayAdapter.class);

    private final ExternalPaymentGatewayClient client;

    public ResilientPaymentGatewayAdapter(ExternalPaymentGatewayClient client) {
        this.client = client;
    }

    @Override
    @CircuitBreaker(name = BREAKER, fallbackMethod = "deferPayment")
    public PaymentAuthorization authorize(OrderId orderId, CustomerId customerId, Money amount) {
        long minor = ExternalPaymentGatewayClient.toMinorUnits(amount.amount(),
                amount.currency().getDefaultFractionDigits());
        var response = client.charge(orderId.toString(), customerId.value(), minor,
                amount.currency().getCurrencyCode());
        if (!"00".equals(response.responseCode())) {
            // Business decline is NOT a technical failure: translated to the domain, never deferred,
            // and not recorded by the breaker (only PaymentGatewayUnavailableException is, see application.yml).
            throw new PaymentDeclinedException("Payment declined: " + response.responseText());
        }
        return new PaymentAuthorization(response.transactionId(), PaymentStatus.AUTHORIZED, response.responseText());
    }

    /** Fallback while CLOSED: the gateway itself failed (timeout / 5xx). */
    public PaymentAuthorization deferPayment(OrderId orderId, CustomerId customerId, Money amount,
                                             PaymentGatewayUnavailableException cause) {
        log.warn("Payment gateway failed for order {} ({}): deferring capture", orderId, cause.getMessage());
        return deferred(orderId, "Gateway unavailable - capture queued for retry");
    }

    /** Fallback while OPEN: the breaker short-circuited, the gateway was not even called. */
    public PaymentAuthorization deferPayment(OrderId orderId, CustomerId customerId, Money amount,
                                             CallNotPermittedException cause) {
        log.warn("Circuit '{}' OPEN - order {} accepted with deferred payment", BREAKER, orderId);
        return deferred(orderId, "Circuit open - capture queued for retry");
    }

    private static PaymentAuthorization deferred(OrderId orderId, String message) {
        return new PaymentAuthorization("DEFERRED-" + orderId, PaymentStatus.DEFERRED_PENDING, message);
    }
}
