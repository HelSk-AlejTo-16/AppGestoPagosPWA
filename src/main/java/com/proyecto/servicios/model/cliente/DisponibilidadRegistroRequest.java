package com.proyecto.servicios.model.cliente;

import jakarta.validation.constraints.Size;

public record DisponibilidadRegistroRequest(
        @Size(max = 100, message = "El correo electrónico no puede exceder los 100 caracteres")
        @TextoSeguro
        String correo,

        @Size(max = 18, message = "La CURP no puede exceder los 18 caracteres")
        @TextoSeguro
        String curp,

        @Size(max = 13, message = "El RFC no puede exceder los 13 caracteres")
        @TextoSeguro
        String rfc
) {
}
