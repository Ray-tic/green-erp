package com.greenerp.core.order;

import com.greenerp.core.common.PageResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/customer-orders")
@RequiredArgsConstructor
public class OrderController {

    private static final String USER_HEADER = "X-User";
    private static final String DEFAULT_USER = "system";

    private final OrderService orderService;

    @GetMapping
    public PageResponse<OrderDtos.Response> list(
            @RequestParam(required = false) OrderStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return orderService.list(status, page, size);
    }

    @GetMapping("/{id}")
    public OrderDtos.Response get(@PathVariable Long id) {
        return orderService.get(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public OrderDtos.Response create(
            @Valid @RequestBody OrderDtos.Request request,
            @RequestHeader(value = USER_HEADER, defaultValue = DEFAULT_USER) String user) {
        return orderService.create(request, user);
    }

    @PutMapping("/{id}")
    public OrderDtos.Response update(@PathVariable Long id, @Valid @RequestBody OrderDtos.Request request) {
        return orderService.update(id, request);
    }

    @PatchMapping("/{id}/confirm")
    public OrderDtos.Response confirm(@PathVariable Long id) {
        return orderService.confirm(id);
    }

    @PatchMapping("/{id}/deliver")
    public OrderDtos.Response deliver(
            @PathVariable Long id, @RequestHeader(value = USER_HEADER, defaultValue = DEFAULT_USER) String user) {
        return orderService.deliver(id, user);
    }

    @PatchMapping("/{id}/cancel")
    public OrderDtos.Response cancel(@PathVariable Long id) {
        return orderService.cancel(id);
    }
}
