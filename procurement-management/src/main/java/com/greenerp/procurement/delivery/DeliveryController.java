package com.greenerp.procurement.delivery;

import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class DeliveryController {

    private static final String USER_HEADER = "X-User";
    private static final String DEFAULT_USER = "system";

    private final DeliveryService deliveryService;

    public DeliveryController(DeliveryService deliveryService) {
        this.deliveryService = deliveryService;
    }

    @GetMapping("/deliveries")
    public List<DeliveryDtos.Response> list(@RequestParam(required = false) DeliveryStatus status) {
        return deliveryService.list(status);
    }

    @GetMapping("/deliveries/{id}")
    public DeliveryDtos.Response get(@PathVariable Long id) {
        return deliveryService.get(id);
    }

    @GetMapping("/purchase-orders/{orderId}/deliveries")
    public List<DeliveryDtos.Response> listForOrder(@PathVariable Long orderId) {
        return deliveryService.listForOrder(orderId);
    }

    @PostMapping("/purchase-orders/{orderId}/deliveries")
    @ResponseStatus(HttpStatus.CREATED)
    public DeliveryDtos.Response create(
            @PathVariable Long orderId,
            @Valid @RequestBody DeliveryDtos.CreateRequest request,
            @RequestHeader(value = USER_HEADER, defaultValue = DEFAULT_USER) String user) {
        return deliveryService.create(orderId, request, user);
    }

    @PatchMapping("/deliveries/{id}/ship")
    public DeliveryDtos.Response ship(@PathVariable Long id) {
        return deliveryService.ship(id);
    }

    @PatchMapping("/deliveries/{id}/reschedule")
    public DeliveryDtos.Response reschedule(
            @PathVariable Long id, @Valid @RequestBody DeliveryDtos.RescheduleRequest request) {
        return deliveryService.reschedule(id, request);
    }

    @PatchMapping("/deliveries/{id}/cancel")
    public DeliveryDtos.Response cancel(@PathVariable Long id) {
        return deliveryService.cancel(id);
    }
}
