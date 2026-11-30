package com.proyecto.servicios.model.pagos;

import com.proyecto.servicios.entity.pagos.EstadoPagoServicio;
import com.proyecto.servicios.model.cliente.TextoSeguro;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Criterios de búsqueda para el historial de pagos de servicios.
 * Se reciben exclusivamente por @RequestBody en formato JSON (sin @RequestParam ni @PathVariable).
 */
public record PagoBusquedaRequest(
        @Pattern(regexp = "^\\d{1,20}$", message = "El número de cuenta debe contener solo dígitos (máximo 20).")
        String numeroCuenta,

        EstadoPagoServicio estado,

        @Size(max = 60, message = "El UPC no puede exceder 60 caracteres.")
        @TextoSeguro
        String upc,

        @Size(max = 60, message = "La referencia no puede exceder 60 caracteres.")
        @TextoSeguro
        String referencia,

        @Size(max = 30, message = "El identificador de servicio no puede exceder 30 caracteres.")
        @TextoSeguro
        String idServicio,

        @Size(max = 30, message = "El identificador de producto no puede exceder 30 caracteres.")
        @TextoSeguro
        String idProducto,

        @Min(value = 0, message = "La página debe ser mayor o igual a 0.")
        Integer pagina,

        @Min(value = 1, message = "El tamaño mínimo es 1.")
        @Max(value = 100, message = "El tamaño máximo es 100.")
        Integer tamano
) {
    public PagoBusquedaRequest {
        pagina = pagina == null ? 0 : pagina;
        tamano = tamano == null ? 20 : tamano;
    }
}

