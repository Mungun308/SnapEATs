package com.architecture.capstone.infrastructure.payment;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Simulated third-party payment gateway client (think of a QPay / bank card API).
 * It speaks the <em>foreign</em> model (string response codes, minor units) that the core domain must
 * never see - the {@link ResilientPaymentGatewayAdapter} translates it (Anti-Corruption Layer).
 * Latency and failure rate are configurable so the circuit breaker can be demonstrated live.
 */
@Component
public class ExternalPaymentGatewayClient {

    /** Raw gateway response in the vendor's vocabulary. "00" = approved. */
    public record GatewayResponse(String transactionId, String responseCode, String responseText) {
    }

    private final long latencyMs;
    private final double failureRate;

    public ExternalPaymentGatewayClient(
            @Value("${payment.gateway.simulated-latency-ms:50}") long latencyMs,
            @Value("${payment.gateway.simulated-failure-rate:0.0}") double failureRate) {
        this.latencyMs = latencyMs;
        this.failureRate = failureRate;
    }

    public GatewayResponse charge(String merchantOrderRef, String payerRef, long amountMinorUnits, String currency) {
        sleep(latencyMs);
        if (ThreadLocalRandom.current().nextDouble() < failureRate) {
            throw new PaymentGatewayUnavailableException("Gateway timeout for order " + merchantOrderRef);
        }
        return new GatewayResponse("TXN-" + UUID.randomUUID(), "00", "APPROVED " + amountMinorUnits + " " + currency);
    }

    static long toMinorUnits(BigDecimal amount, int fractionDigits) {
        return amount.movePointRight(fractionDigits).longValueExact();
    }

    private static void sleep(long ms) {
        if (ms <= 0) return;
        try {
            Thread.sleep(ms);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    /** Technical failure of the remote gateway (timeout, 5xx). Counted by the circuit breaker. */
    public static class PaymentGatewayUnavailableException extends RuntimeException {
        public PaymentGatewayUnavailableException(String message) {
            super(message);
        }
    }
}
