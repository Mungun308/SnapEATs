package com.architecture.capstone.infrastructure;

import com.architecture.capstone.domain.model.PaymentStatus;
import com.architecture.capstone.domain.port.PaymentPort;
import com.architecture.capstone.domain.vo.CustomerId;
import com.architecture.capstone.domain.vo.Money;
import com.architecture.capstone.domain.vo.OrderId;
import com.architecture.capstone.domain.vo.PaymentAuthorization;
import com.architecture.capstone.infrastructure.payment.ExternalPaymentGatewayClient;
import com.architecture.capstone.infrastructure.payment.ExternalPaymentGatewayClient.PaymentGatewayUnavailableException;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Verifies the ISO 25010 fault-tolerance scenario (docs/quality-scenario.md):
 * gateway keeps failing -> breaker OPENs -> calls short-circuit to the DEFERRED fallback
 * without touching the gateway, and each fallback returns fast.
 */
@SpringBootTest
class PaymentCircuitBreakerTest {

    @MockBean ExternalPaymentGatewayClient gateway;
    @Autowired PaymentPort paymentPort;
    @Autowired CircuitBreakerRegistry registry;

    private CircuitBreaker breaker;

    @BeforeEach
    void reset() {
        breaker = registry.circuitBreaker("paymentGateway");
        breaker.reset();
    }

    @Test
    void healthy_gateway_authorizes_payment() {
        when(gateway.charge(anyString(), anyString(), anyLong(), anyString()))
                .thenReturn(new ExternalPaymentGatewayClient.GatewayResponse("TXN-1", "00", "APPROVED"));
        PaymentAuthorization auth = paymentPort.authorize(OrderId.newId(), new CustomerId("c"), Money.mnt(28_000));
        assertThat(auth.status()).isEqualTo(PaymentStatus.AUTHORIZED);
        assertThat(breaker.getState()).isEqualTo(CircuitBreaker.State.CLOSED);
    }

    @Test
    void failing_gateway_opens_circuit_and_fallback_short_circuits() {
        when(gateway.charge(anyString(), anyString(), anyLong(), anyString()))
                .thenThrow(new PaymentGatewayUnavailableException("timeout"));

        // minimum-number-of-calls = 5, failure-rate-threshold = 50%
        for (int i = 0; i < 5; i++) {
            PaymentAuthorization auth = paymentPort.authorize(OrderId.newId(), new CustomerId("c"), Money.mnt(28_000));
            assertThat(auth.status()).isEqualTo(PaymentStatus.DEFERRED_PENDING);
        }
        assertThat(breaker.getState()).isEqualTo(CircuitBreaker.State.OPEN);

        clearInvocations(gateway);
        long start = System.nanoTime();
        PaymentAuthorization auth = paymentPort.authorize(OrderId.newId(), new CustomerId("c"), Money.mnt(28_000));
        long elapsedMs = (System.nanoTime() - start) / 1_000_000;

        assertThat(auth.status()).isEqualTo(PaymentStatus.DEFERRED_PENDING);
        assertThat(auth.message()).contains("Circuit open");
        verify(gateway, never()).charge(anyString(), anyString(), anyLong(), anyString());
        assertThat(elapsedMs).isLessThan(50); // generous CI bound; target in scenario is < 5 ms
    }
}
