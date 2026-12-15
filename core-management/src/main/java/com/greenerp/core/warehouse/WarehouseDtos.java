package com.greenerp.core.warehouse;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public final class WarehouseDtos {

    private WarehouseDtos() {
    }

    public record Request(
            @NotBlank(message = "Le code est obligatoire")
            @Size(max = 30, message = "Le code ne doit pas dépasser 30 caractères")
            String code,
            @NotBlank(message = "Le nom est obligatoire")
            @Size(max = 100, message = "Le nom ne doit pas dépasser 100 caractères")
            String name,
            @Size(max = 255, message = "L'adresse ne doit pas dépasser 255 caractères")
            String address) {
    }

    public record Response(Long id, String code, String name, String address, boolean active) {

        public static Response from(Warehouse warehouse) {
            return new Response(
                    warehouse.getId(),
                    warehouse.getCode(),
                    warehouse.getName(),
                    warehouse.getAddress(),
                    warehouse.isActive());
        }
    }
}
