package com.proyecto.servicios.model.cliente;

import java.time.OffsetDateTime;
import java.util.UUID;

public record UsuarioResponse(
        UUID id,
        UUID clienteId,
        String correo,
        String rol,
        boolean activo,
        OffsetDateTime fechaCreacion,
        OffsetDateTime fechaActualizacion,
        boolean totpHabilitado,
        String metodo2faPreferido
) {
    public UsuarioResponse(UUID id, UUID clienteId, String correo, boolean activo,
                           OffsetDateTime fechaCreacion, OffsetDateTime fechaActualizacion) {
        this(id, clienteId, correo, "ROLE_USER", activo, fechaCreacion, fechaActualizacion, false, "TOTP");
    }

    public UsuarioResponse(UUID id, UUID clienteId, String correo, String rol, boolean activo,
                           OffsetDateTime fechaCreacion, OffsetDateTime fechaActualizacion) {
        this(id, clienteId, correo, rol, activo, fechaCreacion, fechaActualizacion, false, "TOTP");
    }

    public UsuarioResponse(UUID id, UUID clienteId, String correo, String rol, boolean activo,
                           OffsetDateTime fechaCreacion, OffsetDateTime fechaActualizacion,
                           boolean totpHabilitado) {
        this(id, clienteId, correo, rol, activo, fechaCreacion, fechaActualizacion, totpHabilitado, "TOTP");
    }
}
