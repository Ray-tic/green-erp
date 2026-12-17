package com.greenerp.core.product;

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
@RequestMapping("/products")
@RequiredArgsConstructor
public class ProductController {

    private final ProductService productService;

    @GetMapping
    public List<ProductDtos.Response> list() {
        return productService.list();
    }

    @GetMapping("/{id}")
    public ProductDtos.Response get(@PathVariable Long id) {
        return productService.get(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ProductDtos.Response create(@Valid @RequestBody ProductDtos.Request request) {
        return productService.create(request);
    }

    @PutMapping("/{id}")
    public ProductDtos.Response update(@PathVariable Long id, @Valid @RequestBody ProductDtos.Request request) {
        return productService.update(id, request);
    }

    @PatchMapping("/{id}/deactivate")
    public ProductDtos.Response deactivate(@PathVariable Long id) {
        return productService.deactivate(id);
    }
}
