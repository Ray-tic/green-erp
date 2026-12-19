package com.greenerp.core.customer;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public final class CustomerDtos {

    private CustomerDtos() {
    }

    public record Request(
            @NotBlank(message = "Le code est obligatoire")
            @Size(max = 30, message = "Le code ne doit pas dépasser 30 caractères")
            String code,
            @NotBlank(message = "Le nom est obligatoire")
            @Size(max = 150, message = "Le nom ne doit pas dépasser 150 caractères")
            String name,
            @Email(message = "L'adresse e-mail est invalide")
            @Size(max = 150, message = "L'adresse e-mail ne doit pas dépasser 150 caractères")
            String email,
            @Size(max = 40, message = "Le téléphone ne doit pas dépasser 40 caractères")
            String phone,
            @Size(max = 255, message = "L'adresse ne doit pas dépasser 255 caractères")
            String address) {
    }

    public record Response(Long id, String code, String name, String email, String phone, String address, boolean active) {

        public static Response from(Customer customer) {
            return new Response(
                    customer.getId(),
                    customer.getCode(),
                    customer.getName(),
                    customer.getEmail(),
                    customer.getPhone(),
                    customer.getAddress(),
                    customer.isActive());
        }
    }
}
