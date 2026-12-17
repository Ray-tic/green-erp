package com.greenerp.core.product;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

public final class ProductDtos {

    private ProductDtos() {
    }

    public record Request(
            @NotBlank(message = "La référence est obligatoire")
            @Size(max = 50, message = "La référence ne doit pas dépasser 50 caractères")
            String reference,
            @NotBlank(message = "Le nom est obligatoire")
            @Size(max = 150, message = "Le nom ne doit pas dépasser 150 caractères")
            String name,
            @Size(max = 1000, message = "La description ne doit pas dépasser 1000 caractères")
            String description,
            @NotNull(message = "La catégorie est obligatoire")
            Long categoryId,
            @NotBlank(message = "L'unité est obligatoire")
            @Size(max = 20, message = "L'unité ne doit pas dépasser 20 caractères")
            String unit,
            @NotNull(message = "Le seuil minimal est obligatoire")
            @PositiveOrZero(message = "Le seuil minimal ne peut pas être négatif")
            @Digits(integer = 11, fraction = 3, message = "Le seuil minimal accepte 11 chiffres et 3 décimales au maximum")
            BigDecimal minimumThreshold) {
    }

    public record Response(
            Long id,
            String reference,
            String name,
            String description,
            Long categoryId,
            String categoryName,
            String unit,
            BigDecimal minimumThreshold,
            boolean active) {

        public static Response from(Product product) {
            return new Response(
                    product.getId(),
                    product.getReference(),
                    product.getName(),
                    product.getDescription(),
                    product.getCategory().getId(),
                    product.getCategory().getName(),
                    product.getUnit(),
                    product.getMinimumThreshold(),
                    product.isActive());
        }
    }
}
