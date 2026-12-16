package com.greenerp.sustainability.emission;

import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/emission-factors")
public class EmissionFactorController {

    private final EmissionFactorService service;

    public EmissionFactorController(EmissionFactorService service) {
        this.service = service;
    }

    @GetMapping
    public List<EmissionFactorDtos.Response> list(
            @RequestParam(required = false) ActivityType activityType,
            @RequestParam(required = false) String subjectCode) {
        return service.list(activityType, subjectCode);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public EmissionFactorDtos.Response create(@Valid @RequestBody EmissionFactorDtos.CreateRequest request) {
        return service.create(request);
    }

    @PutMapping("/{id}")
    public EmissionFactorDtos.Response update(
            @PathVariable Long id, @Valid @RequestBody EmissionFactorDtos.UpdateRequest request) {
        return service.update(id, request);
    }
}
