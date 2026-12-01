package com.proyecto.servicios.model.cliente;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record Reenviar2faRequest(
        @NotBlank(message = "El ticket temporal de 2FA es obligatorio.")
        String ticketTemporal,

        @Pattern(regexp = "(?i)^(TOTP|EMAIL)?$", message = "Método de autenticación 2FA no válido")
        String metodo2fa
) {
    public Reenviar2faRequest(String ticketTemporal) {
        this(ticketTemporal, null);
    }

    public String obtenerMetodo2faNormalizado() {
        return "EMAIL".equalsIgnoreCase(metodo2fa != null ? metodo2fa.trim() : "")
                ? "EMAIL"
                : "TOTP";
    }
}
