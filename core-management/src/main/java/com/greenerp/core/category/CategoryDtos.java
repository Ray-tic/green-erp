package com.greenerp.core.category;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public final class CategoryDtos {

    private CategoryDtos() {
    }

    public record Request(
            @NotBlank(message = "Le nom est obligatoire")
            @Size(max = 100, message = "Le nom ne doit pas dépasser 100 caractères")
            String name,
            @Size(max = 500, message = "La description ne doit pas dépasser 500 caractères")
            String description) {
    }

    public record Response(Long id, String name, String description, boolean active) {

        public static Response from(Category category) {
            return new Response(category.getId(), category.getName(), category.getDescription(), category.isActive());
        }
    }
}
