package com.greenerp.core.warehouse;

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
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/warehouses")
@RequiredArgsConstructor
public class WarehouseController {

    private final WarehouseService warehouseService;

    @GetMapping
    public List<WarehouseDtos.Response> list() {
        return warehouseService.list();
    }

    @GetMapping("/{id}")
    public WarehouseDtos.Response get(@PathVariable Long id) {
        return warehouseService.get(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public WarehouseDtos.Response create(@Valid @RequestBody WarehouseDtos.Request request) {
        return warehouseService.create(request);
    }

    @PutMapping("/{id}")
    public WarehouseDtos.Response update(@PathVariable Long id, @Valid @RequestBody WarehouseDtos.Request request) {
        return warehouseService.update(id, request);
    }

    @PatchMapping("/{id}/deactivate")
    public WarehouseDtos.Response deactivate(@PathVariable Long id) {
        return warehouseService.deactivate(id);
    }
}
