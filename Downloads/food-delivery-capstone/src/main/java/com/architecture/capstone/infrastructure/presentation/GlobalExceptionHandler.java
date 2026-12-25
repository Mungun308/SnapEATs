package com.architecture.capstone.infrastructure.presentation;

import com.architecture.capstone.application.exception.OrderNotFoundException;
import com.architecture.capstone.domain.exception.IllegalOrderStateTransitionException;
import com.architecture.capstone.domain.exception.InvalidOrderException;
import com.architecture.capstone.domain.exception.OrderLineNotFoundException;
import com.architecture.capstone.domain.exception.PaymentDeclinedException;
import io.github.resilience4j.ratelimiter.RequestNotPermitted;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

import java.net.URI;

/**
 * Translates exceptions into RFC 9457 ProblemDetail responses (arc42 section 8).
 * Bean Validation failures (400) are handled by the inherited ResponseEntityExceptionHandler.
 */
@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

    @ExceptionHandler({InvalidOrderException.class, IllegalArgumentException.class})
    ProblemDetail badRequest(RuntimeException ex) {
        return problem(HttpStatus.BAD_REQUEST, "invalid-order", "Invalid order", ex.getMessage());
    }

    @ExceptionHandler({OrderNotFoundException.class, OrderLineNotFoundException.class})
    ProblemDetail notFound(RuntimeException ex) {
        return problem(HttpStatus.NOT_FOUND, "not-found", "Resource not found", ex.getMessage());
    }

    @ExceptionHandler(IllegalOrderStateTransitionException.class)
    ProblemDetail conflict(IllegalOrderStateTransitionException ex) {
        return problem(HttpStatus.CONFLICT, "state-conflict", "Order state conflict", ex.getMessage());
    }

    @ExceptionHandler(ObjectOptimisticLockingFailureException.class)
    ProblemDetail concurrentUpdate(ObjectOptimisticLockingFailureException ex) {
        return problem(HttpStatus.CONFLICT, "concurrent-update", "Concurrent modification",
                "The order was changed by another request; reload and retry.");
    }

    @ExceptionHandler(PaymentDeclinedException.class)
    ProblemDetail paymentDeclined(PaymentDeclinedException ex) {
        return problem(HttpStatus.PAYMENT_REQUIRED, "payment-declined", "Payment declined", ex.getMessage());
    }

    @ExceptionHandler(RequestNotPermitted.class)
    ProblemDetail rateLimited(RequestNotPermitted ex) {
        return problem(HttpStatus.TOO_MANY_REQUESTS, "rate-limited", "Too many orders",
                "Order intake is temporarily throttled; retry in a moment.");
    }

    private static ProblemDetail problem(HttpStatus status, String type, String title, String detail) {
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(status, detail);
        pd.setType(URI.create("https://food-delivery.example/problems/" + type));
        pd.setTitle(title);
        return pd;
    }
}
