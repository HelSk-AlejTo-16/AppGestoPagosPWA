package com.proyecto.servicios.model.pagos;

import com.proyecto.servicios.model.cliente.TextoSeguro;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

/**
 * Solicitud especializada para transacciones de liquidación de facturas y servicios públicos/privados.
 * Requiere el número de referencia, recibo o contrato de la empresa prestadora.
 */
public record PagoServicioRequest(
        @NotBlank(message = "El número de cuenta es obligatorio.")
        @Pattern(regexp = "^\\d{20}$", message = "El número de cuenta debe contener exactamente 20 dígitos numéricos.")
        String numCuenta,

        @NotBlank(message = "La contraseña o PIN de autorización es obligatorio.")
        String pinAutorizacion,

        @NotBlank(message = "Debes seleccionar el servicio a pagar.")
        @Size(max = 30, message = "El identificador de servicio es demasiado largo.")
        @Pattern(regexp = "^[A-Za-z0-9_-]{1,30}$", message = "El identificador de servicio contiene caracteres no permitidos.")
        String idServicio,

        @NotBlank(message = "Debes seleccionar el tipo de servicio o producto.")
        @Size(max = 30, message = "El identificador de producto es demasiado largo.")
        @Pattern(regexp = "^[A-Za-z0-9_-]{1,30}$", message = "El identificador de producto contiene caracteres no permitidos.")
        String idProducto,

        @NotBlank(message = "La referencia o número de servicio es obligatoria.")
        @Size(min = 3, max = 60, message = "La referencia debe tener entre 3 y 60 caracteres.")
        @TextoSeguro
        String referencia,

        @NotNull(message = "El monto a pagar es obligatorio.")
        @DecimalMin(value = "0.01", message = "El monto a pagar debe ser mayor a cero.")
        @Digits(integer = 10, fraction = 2, message = "El monto no puede tener más de 2 decimales.")
        BigDecimal monto
) {
}
