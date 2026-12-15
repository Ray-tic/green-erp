package com.greenerp.core.category;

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
@RequestMapping("/categories")
@RequiredArgsConstructor
public class CategoryController {

    private final CategoryService categoryService;

    @GetMapping
    public List<CategoryDtos.Response> list() {
        return categoryService.list();
    }

    @GetMapping("/{id}")
    public CategoryDtos.Response get(@PathVariable Long id) {
        return categoryService.get(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public CategoryDtos.Response create(@Valid @RequestBody CategoryDtos.Request request) {
        return categoryService.create(request);
    }

    @PutMapping("/{id}")
    public CategoryDtos.Response update(@PathVariable Long id, @Valid @RequestBody CategoryDtos.Request request) {
        return categoryService.update(id, request);
    }

    @PatchMapping("/{id}/deactivate")
    public CategoryDtos.Response deactivate(@PathVariable Long id) {
        return categoryService.deactivate(id);
    }
}
