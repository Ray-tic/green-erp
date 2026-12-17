package com.greenerp.sustainability.threshold;

import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/thresholds")
public class ThresholdController {

    private final ThresholdService service;

    public ThresholdController(ThresholdService service) {
        this.service = service;
    }

    @GetMapping
    public List<ThresholdDtos.Response> list() {
        return service.list();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ThresholdDtos.Response create(@Valid @RequestBody ThresholdDtos.Request request) {
        return service.create(request);
    }

    @PatchMapping("/{id}/deactivate")
    public ThresholdDtos.Response deactivate(@PathVariable Long id) {
        return service.deactivate(id);
    }
}
