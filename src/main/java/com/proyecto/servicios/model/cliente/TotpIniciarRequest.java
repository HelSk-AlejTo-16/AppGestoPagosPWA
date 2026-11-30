package com.proyecto.servicios.model.cliente;

import jakarta.validation.constraints.NotBlank;

public record TotpIniciarRequest(
        @NotBlank(message = "La contraseña actual es obligatoria.")
        String passwordActual
) {
}
