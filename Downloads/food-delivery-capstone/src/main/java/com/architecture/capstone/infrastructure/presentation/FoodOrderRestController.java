package com.architecture.capstone.infrastructure.presentation;

import com.architecture.capstone.application.FoodOrderApplicationService;
import com.architecture.capstone.application.dto.OrderView;
import com.architecture.capstone.application.dto.PlaceOrderCommand;
import com.architecture.capstone.infrastructure.presentation.dto.CreateOrderRequest;
import com.architecture.capstone.infrastructure.presentation.dto.HandOverRequest;
import io.github.resilience4j.ratelimiter.annotation.RateLimiter;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.headers.Header;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;
import java.util.UUID;

/** Primary (driving) adapter: translates HTTP into application use cases. No business logic here. */
@RestController
@RequestMapping("/api/v1/orders")
@Tag(name = "Food Orders", description = "Order lifecycle: place, prepare, pick up, deliver, cancel")
public class FoodOrderRestController {

    private final FoodOrderApplicationService service;

    public FoodOrderRestController(FoodOrderApplicationService service) {
        this.service = service;
    }

    @PostMapping
    @RateLimiter(name = "orderIntake")
    @Operation(summary = "Place a food order",
            description = "Validates the basket, authorizes payment (circuit-breaker protected) and routes every line to a kitchen station.")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Order accepted and routed to the kitchen",
                    headers = @Header(name = "Location", description = "URI of the new order")),
            @ApiResponse(responseCode = "400", description = "Validation error, unknown SKU or basket below minimum"),
            @ApiResponse(responseCode = "429", description = "Order intake rate limit exceeded")})
    public ResponseEntity<OrderView> placeOrder(@Valid @RequestBody CreateOrderRequest request) {
        var a = request.deliveryAddress();
        var command = new PlaceOrderCommand(request.customerId(),
                new PlaceOrderCommand.Address(a.street(), a.district(), a.latitude(), a.longitude()),
                request.lines().stream().map(l -> new PlaceOrderCommand.Line(l.sku(), l.quantity())).toList());
        OrderView created = service.placeOrder(command);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest().path("/{id}")
                .buildAndExpand(created.orderId()).toUri();
        return ResponseEntity.created(location).body(created);
    }

    @GetMapping("/{orderId}")
    @Operation(summary = "Get an order with its kitchen station assignments")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Order found"),
            @ApiResponse(responseCode = "404", description = "Order not found")})
    public OrderView getOrder(@PathVariable UUID orderId) {
        return service.getOrder(orderId);
    }

    @PostMapping("/{orderId}/lines/{lineId}/prepared")
    @Operation(summary = "Kitchen station marks one line as prepared",
            description = "When the last line is prepared the order becomes READY_FOR_PICKUP and Courier Dispatch is notified asynchronously.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Line prepared"),
            @ApiResponse(responseCode = "404", description = "Order or line not found"),
            @ApiResponse(responseCode = "409", description = "Line already prepared or order not IN_KITCHEN")})
    public OrderView markLinePrepared(@PathVariable UUID orderId, @PathVariable UUID lineId) {
        return service.markLinePrepared(orderId, lineId);
    }

    @PostMapping("/{orderId}/pickup")
    @Operation(summary = "Courier picks up a ready order")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Order handed over to courier"),
            @ApiResponse(responseCode = "400", description = "Missing courierId"),
            @ApiResponse(responseCode = "404", description = "Order not found"),
            @ApiResponse(responseCode = "409", description = "Order is not READY_FOR_PICKUP")})
    public OrderView pickUp(@PathVariable UUID orderId, @Valid @RequestBody HandOverRequest request) {
        return service.handOverToCourier(orderId, request.courierId());
    }

    @PostMapping("/{orderId}/delivery")
    @Operation(summary = "Courier confirms delivery")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Order delivered"),
            @ApiResponse(responseCode = "404", description = "Order not found"),
            @ApiResponse(responseCode = "409", description = "Order is not PICKED_UP")})
    public OrderView confirmDelivery(@PathVariable UUID orderId) {
        return service.confirmDelivery(orderId);
    }

    @DeleteMapping("/{orderId}")
    @Operation(summary = "Cancel an order before any food is prepared")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Order cancelled"),
            @ApiResponse(responseCode = "404", description = "Order not found"),
            @ApiResponse(responseCode = "409", description = "Kitchen already prepared food or order already finished")})
    public ResponseEntity<Void> cancel(@PathVariable UUID orderId,
                                       @RequestParam(required = false) String reason) {
        service.cancelOrder(orderId, reason);
        return ResponseEntity.noContent().build();
    }
}
