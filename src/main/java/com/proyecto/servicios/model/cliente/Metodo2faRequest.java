package com.proyecto.servicios.model.cliente;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record Metodo2faRequest(
        @NotBlank(message = "El método de verificación 2FA es obligatorio")
        @Pattern(regexp = "(?i)^(TOTP|EMAIL)$", message = "Método de autenticación 2FA no válido (use TOTP o EMAIL)")
        String metodo2fa
) {
    public String normalizado() {
        return "EMAIL".equalsIgnoreCase(metodo2fa != null ? metodo2fa.trim() : "")
                ? "EMAIL"
                : "TOTP";
    }
}
