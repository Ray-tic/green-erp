package com.greenerp.procurement.supplier;

import jakarta.validation.Valid;
import java.util.List;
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
@RequestMapping("/suppliers")
public class SupplierController {

    private final SupplierService supplierService;

    public SupplierController(SupplierService supplierService) {
        this.supplierService = supplierService;
    }

    @GetMapping
    public List<SupplierDtos.Response> list() {
        return supplierService.list();
    }

    @GetMapping("/{id}")
    public SupplierDtos.Response get(@PathVariable Long id) {
        return supplierService.get(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public SupplierDtos.Response create(@Valid @RequestBody SupplierDtos.Request request) {
        return supplierService.create(request);
    }

    @PutMapping("/{id}")
    public SupplierDtos.Response update(@PathVariable Long id, @Valid @RequestBody SupplierDtos.Request request) {
        return supplierService.update(id, request);
    }

    @PatchMapping("/{id}/deactivate")
    public SupplierDtos.Response deactivate(@PathVariable Long id) {
        return supplierService.deactivate(id);
    }
}
