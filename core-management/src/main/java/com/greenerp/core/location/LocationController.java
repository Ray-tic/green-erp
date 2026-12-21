package com.greenerp.core.location;

import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
public class LocationController {

    private final LocationService locationService;

    @GetMapping("/warehouses/{warehouseId}/locations")
    public List<LocationDtos.Response> list(@PathVariable Long warehouseId) {
        return locationService.list(warehouseId);
    }

    @PostMapping("/warehouses/{warehouseId}/locations")
    @ResponseStatus(HttpStatus.CREATED)
    public LocationDtos.Response create(@PathVariable Long warehouseId, @Valid @RequestBody LocationDtos.Request request) {
        return locationService.create(warehouseId, request);
    }

    @PutMapping("/locations/{id}")
    public LocationDtos.Response update(@PathVariable Long id, @Valid @RequestBody LocationDtos.Request request) {
        return locationService.update(id, request);
    }

    @PatchMapping("/locations/{id}/deactivate")
    public LocationDtos.Response deactivate(@PathVariable Long id) {
        return locationService.deactivate(id);
    }
}
