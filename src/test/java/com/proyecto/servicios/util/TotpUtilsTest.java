package com.proyecto.servicios.util;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TotpUtilsTest {

    // Secreto oficial de prueba RFC 6238 para SHA-1: "12345678901234567890"
    private static final String RFC_6238_SECRET_BASE32 =
            TotpUtils.codificarBase32("12345678901234567890".getBytes(StandardCharsets.US_ASCII));

    @Test
    void rfc6238_vectorSha1_generaYValidaCorrectamente() {
        // RFC 6238 Apéndice B: instante epoch 59s -> 94287082 (últimos 6 dígitos: 287082)
        Instant instante = Instant.ofEpochSecond(59);
        assertEquals("287082", TotpUtils.generarCodigoEnInstante(RFC_6238_SECRET_BASE32, instante));
        assertTrue(TotpUtils.verificarCodigoEnInstante(RFC_6238_SECRET_BASE32, "287082", instante));
    }

    @Test
    void verificarCodigoEnInstante_toleraVentanaDeTreintaSegundos() {
        String secreto = TotpUtils.generarSecretoBase32();
        Instant base = Instant.ofEpochSecond(1_700_000_010L);
        String codigoActual = TotpUtils.generarCodigoEnInstante(secreto, base);

        assertTrue(TotpUtils.verificarCodigoEnInstante(secreto, codigoActual, base.plusSeconds(30)));
        assertTrue(TotpUtils.verificarCodigoEnInstante(secreto, codigoActual, base.minusSeconds(30)));
        assertFalse(TotpUtils.verificarCodigoEnInstante(secreto, codigoActual, base.plusSeconds(90)));
        assertFalse(TotpUtils.verificarCodigoEnInstante(secreto, "abc123", base));
        assertFalse(TotpUtils.verificarCodigoEnInstante(secreto, "12345", base));
    }

    @Test
    void generarSecretoYUri_formatoValidoParaAuthenticator() {
        String secreto1 = TotpUtils.generarSecretoBase32();
        String secreto2 = TotpUtils.generarSecretoBase32();

        assertEquals(32, secreto1.length());
        assertTrue(secreto1.matches("^[A-Z2-7]{32}$"));
        assertNotEquals(secreto1, secreto2);

        String uri = TotpUtils.generarOtpAuthUri("Banca Digital", "cliente@ejemplo.com", secreto1);
        assertTrue(uri.startsWith("otpauth://totp/Banca%20Digital:cliente@ejemplo.com?secret=" + secreto1));
        assertTrue(uri.contains("issuer=Banca%20Digital"));
        assertTrue(uri.contains("digits=6"));
        assertTrue(uri.contains("period=30"));

        String manual = TotpUtils.formatearClaveManual(secreto1);
        assertEquals(secreto1, manual.replace(" ", ""));
        assertThrows(IllegalArgumentException.class, () -> TotpUtils.decodificarBase32("INVALIDO189!"));
    }
}
