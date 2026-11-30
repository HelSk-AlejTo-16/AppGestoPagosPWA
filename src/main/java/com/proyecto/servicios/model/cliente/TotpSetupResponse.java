package com.proyecto.servicios.model.cliente;

public record TotpSetupResponse(
        String secretoManual,
        String otpauthUri,
        String emisor,
        String correo,
        boolean totpHabilitado
) {
}
