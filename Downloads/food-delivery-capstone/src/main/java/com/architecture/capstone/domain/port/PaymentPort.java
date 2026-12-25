package com.architecture.capstone.domain.port;

import com.architecture.capstone.domain.vo.CustomerId;
import com.architecture.capstone.domain.vo.Money;
import com.architecture.capstone.domain.vo.OrderId;
import com.architecture.capstone.domain.vo.PaymentAuthorization;

/** Outbound port to the generic Payment context. The adapter is the Anti-Corruption Layer. */
public interface PaymentPort {

    PaymentAuthorization authorize(OrderId orderId, CustomerId customerId, Money amount);
}
