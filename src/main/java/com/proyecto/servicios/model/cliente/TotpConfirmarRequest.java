package com.proyecto.servicios.model.cliente;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record TotpConfirmarRequest(
        @NotBlank(message = "El código de la app de autenticación es obligatorio.")
        @Pattern(regexp = "^\\d{6}$", message = "El código debe tener exactamente 6 dígitos numéricos.")
        String codigoTotp
) {
}
