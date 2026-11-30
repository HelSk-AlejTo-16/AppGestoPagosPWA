package com.proyecto.servicios.util;

import com.proyecto.servicios.exception.ErrorValidacionException;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ReferenciaValidatorTest {

    @Test
    void validarReferencia_rechazaCargasMaliciosasYCaracteresInvalidos() {
        assertThrows(
                ErrorValidacionException.class,
                () -> ReferenciaValidator.validarReferencia("123456' OR '1'='1", 2, false)
        );
        assertThrows(
                ErrorValidacionException.class,
                () -> ReferenciaValidator.validarReferencia("12345; DROP TABLE pagos--", null, false)
        );
        assertThrows(
                ErrorValidacionException.class,
                () -> ReferenciaValidator.validarReferencia("<script>alert(1)</script>", 2, false)
        );
    }

    @Test
    void validarReferencia_permiteReferenciasValidasDeServicioYTelefonia() {
        assertDoesNotThrow(() -> ReferenciaValidator.validarReferencia("5512345678", 1, false));
        assertDoesNotThrow(() -> ReferenciaValidator.validarReferencia("REF-987654321", 2, false));
        assertDoesNotThrow(() -> ReferenciaValidator.validarReferencia("CTA#001/2026", 2, false));
    }
}
