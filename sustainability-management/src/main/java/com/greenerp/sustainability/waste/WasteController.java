package com.greenerp.sustainability.waste;

import jakarta.validation.Valid;
import java.security.Principal;
import java.time.LocalDate;
import java.util.List;
import org.springframework.format.annotation.DateTimeFormat;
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
@RequestMapping
public class WasteController {

    private final WasteService service;

    public WasteController(WasteService service) {
        this.service = service;
    }

    @PostMapping("/waste-records")
    @ResponseStatus(HttpStatus.CREATED)
    public WasteDtos.WasteResponse createWaste(
            @Valid @RequestBody WasteDtos.WasteRequest request,
            Principal principal) {
        return service.createWaste(request, principal.getName());
    }

    @GetMapping("/waste-records")
    public List<WasteDtos.WasteResponse> listWaste(
            @RequestParam(required = false) String wasteType,
            @RequestParam(required = false) String site,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return service.listWaste(wasteType, site, from, to);
    }

    @GetMapping("/waste-records/{id}")
    public WasteDtos.WasteResponse getWaste(@PathVariable Long id) {
        return service.getWaste(id);
    }

    @PostMapping("/waste-records/{id}/recalculate")
    public WasteDtos.WasteResponse recalculateWaste(@PathVariable Long id) {
        return service.recalculateWaste(id);
    }

    @PostMapping("/recycling-records")
    @ResponseStatus(HttpStatus.CREATED)
    public WasteDtos.RecyclingResponse createRecycling(
            @Valid @RequestBody WasteDtos.RecyclingRequest request,
            Principal principal) {
        return service.createRecycling(request, principal.getName());
    }

    @GetMapping("/recycling-records")
    public List<WasteDtos.RecyclingResponse> listRecycling(
            @RequestParam(required = false) String wasteType,
            @RequestParam(required = false) String site,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return service.listRecycling(wasteType, site, from, to);
    }
}
