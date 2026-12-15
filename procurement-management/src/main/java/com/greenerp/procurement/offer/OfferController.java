package com.greenerp.procurement.offer;

import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/purchase-requests/{requestId}/offers")
public class OfferController {

    private final OfferService offerService;

    public OfferController(OfferService offerService) {
        this.offerService = offerService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public OfferDtos.Response create(@PathVariable Long requestId, @Valid @RequestBody OfferDtos.Request request) {
        return offerService.create(requestId, request);
    }

    @GetMapping
    public List<OfferDtos.Response> list(@PathVariable Long requestId) {
        return offerService.list(requestId);
    }

    @GetMapping("/comparison")
    public OfferDtos.Comparison compare(
            @PathVariable Long requestId,
            @RequestParam(defaultValue = "0.5") double priceWeight,
            @RequestParam(defaultValue = "0.3") double leadTimeWeight,
            @RequestParam(defaultValue = "0.2") double environmentWeight) {
        return offerService.compare(requestId, priceWeight, leadTimeWeight, environmentWeight);
    }
}
