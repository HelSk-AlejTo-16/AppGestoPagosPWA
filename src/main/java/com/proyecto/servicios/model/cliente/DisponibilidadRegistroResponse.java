package com.proyecto.servicios.model.cliente;

public record DisponibilidadRegistroResponse(
        Boolean correoDisponible,
        Boolean curpDisponible,
        Boolean rfcDisponible,
        String mensaje
) {
}
