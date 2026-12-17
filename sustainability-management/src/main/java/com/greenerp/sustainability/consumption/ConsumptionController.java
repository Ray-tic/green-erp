package com.greenerp.sustainability.consumption;

import jakarta.validation.Valid;
import java.time.LocalDate;
import java.util.List;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/consumptions")
public class ConsumptionController {

    private static final String USER_HEADER = "X-User";
    private static final String DEFAULT_USER = "system";

    private final ConsumptionService service;

    public ConsumptionController(ConsumptionService service) {
        this.service = service;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ConsumptionDtos.Response create(
            @Valid @RequestBody ConsumptionDtos.Request request,
            @RequestHeader(value = USER_HEADER, defaultValue = DEFAULT_USER) String user) {
        return service.create(request, user);
    }

    @GetMapping
    public List<ConsumptionDtos.Response> list(
            @RequestParam(required = false) String resourceTypeCode,
            @RequestParam(required = false) String site,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return service.list(resourceTypeCode, site, from, to);
    }

    @GetMapping("/{id}")
    public ConsumptionDtos.Response get(@PathVariable Long id) {
        return service.get(id);
    }

    @PostMapping("/{id}/recalculate")
    public ConsumptionDtos.Response recalculate(@PathVariable Long id) {
        return service.recalculate(id);
    }
}
