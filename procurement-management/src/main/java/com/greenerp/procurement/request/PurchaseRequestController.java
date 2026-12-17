package com.greenerp.procurement.request;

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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/purchase-requests")
public class PurchaseRequestController {

    private static final String USER_HEADER = "X-User";
    private static final String DEFAULT_USER = "system";

    private final PurchaseRequestService service;

    public PurchaseRequestController(PurchaseRequestService service) {
        this.service = service;
    }

    @GetMapping
    public List<PurchaseRequestDtos.Response> list(
            @RequestParam(required = false) PurchaseRequestStatus status,
            @RequestParam(required = false) Long productId) {
        return service.list(status, productId);
    }

    @GetMapping("/{id}")
    public PurchaseRequestDtos.Response get(@PathVariable Long id) {
        return service.get(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public PurchaseRequestDtos.Response create(
            @Valid @RequestBody PurchaseRequestDtos.CreateRequest request,
            @RequestHeader(value = USER_HEADER, defaultValue = DEFAULT_USER) String user) {
        return service.create(request, user);
    }

    @PatchMapping("/{id}/validate")
    public PurchaseRequestDtos.Response validate(@PathVariable Long id) {
        return service.validate(id);
    }

    @PatchMapping("/{id}/cancel")
    public PurchaseRequestDtos.Response cancel(@PathVariable Long id) {
        return service.cancel(id);
    }
}
