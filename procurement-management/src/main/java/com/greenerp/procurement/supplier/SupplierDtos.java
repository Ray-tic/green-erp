package com.greenerp.procurement.supplier;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public final class SupplierDtos {

    private SupplierDtos() {
    }

    public record Request(
            @NotBlank(message = "Le nom est obligatoire")
            @Size(max = 150, message = "Le nom ne doit pas dépasser 150 caractères")
            String name,
            @Email(message = "L'adresse e-mail est invalide")
            @Size(max = 150, message = "L'e-mail ne doit pas dépasser 150 caractères")
            String email,
            @Size(max = 40, message = "Le téléphone ne doit pas dépasser 40 caractères")
            String phone,
            @NotBlank(message = "Le pays est obligatoire")
            @Size(max = 80, message = "Le pays ne doit pas dépasser 80 caractères")
            String country,
            @Size(max = 255, message = "L'adresse ne doit pas dépasser 255 caractères")
            String address) {
    }

    public record Response(Long id, String name, String email, String phone, String country, String address, boolean active) {

        public static Response from(Supplier supplier) {
            return new Response(
                    supplier.getId(),
                    supplier.getName(),
                    supplier.getEmail(),
                    supplier.getPhone(),
                    supplier.getCountry(),
                    supplier.getAddress(),
                    supplier.isActive());
        }
    }
}
