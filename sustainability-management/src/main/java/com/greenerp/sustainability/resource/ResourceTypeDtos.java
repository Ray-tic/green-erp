package com.greenerp.sustainability.resource;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public final class ResourceTypeDtos {

    private ResourceTypeDtos() {
    }

    public record Request(
            @NotBlank(message = "Le code est obligatoire")
            @Pattern(regexp = "[A-Z0-9_]{2,30}", message = "Le code doit contenir 2 à 30 majuscules, chiffres ou tirets bas")
            String code,
            @NotBlank(message = "Le nom est obligatoire")
            @Size(max = 100, message = "Le nom ne doit pas dépasser 100 caractères")
            String name,
            @NotBlank(message = "L'unité est obligatoire")
            @Size(max = 20, message = "L'unité ne doit pas dépasser 20 caractères")
            String unit) {
    }

    public record Response(Long id, String code, String name, String unit, boolean active) {

        public static Response from(ResourceType type) {
            return new Response(type.getId(), type.getCode(), type.getName(), type.getUnit(), type.isActive());
        }
    }
}
