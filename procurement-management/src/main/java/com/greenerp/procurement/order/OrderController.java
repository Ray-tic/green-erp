package com.greenerp.procurement.order;

import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/purchase-orders")
public class OrderController {

    private static final String USER_HEADER = "X-User";
    private static final String DEFAULT_USER = "system";

    private final OrderService orderService;

    public OrderController(OrderService orderService) {
        this.orderService = orderService;
    }

    @GetMapping
    public List<OrderDtos.Response> list() {
        return orderService.list();
    }

    @GetMapping("/{id}")
    public OrderDtos.Response get(@PathVariable Long id) {
        return orderService.get(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public OrderDtos.Response create(
            @Valid @RequestBody OrderDtos.CreateRequest request,
            @RequestHeader(value = USER_HEADER, defaultValue = DEFAULT_USER) String user) {
        return orderService.create(request, user);
    }

    @PatchMapping("/{id}/send")
    public OrderDtos.Response send(@PathVariable Long id) {
        return orderService.send(id);
    }

    @PatchMapping("/{id}/cancel")
    public OrderDtos.Response cancel(@PathVariable Long id) {
        return orderService.cancel(id);
    }

    @PostMapping("/{id}/receptions")
    @ResponseStatus(HttpStatus.CREATED)
    public OrderDtos.ReceptionResponse receive(
            @PathVariable Long id,
            @Valid @RequestBody OrderDtos.ReceptionRequest request,
            @RequestHeader(value = USER_HEADER, defaultValue = DEFAULT_USER) String user) {
        return orderService.receive(id, request, user);
    }

    @GetMapping("/{id}/receptions")
    public List<OrderDtos.ReceptionResponse> receptions(@PathVariable Long id) {
        return orderService.listReceptions(id);
    }
}
