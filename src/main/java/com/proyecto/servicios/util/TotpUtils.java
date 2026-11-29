package com.proyecto.servicios.util;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.io.ByteArrayOutputStream;
import java.net.URLEncoder;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Arrays;
import java.util.Locale;

/**
 * Utilidad TOTP (RFC 6238) con HMAC-SHA1, 6 dígitos y ventanas de 30 segundos,
 * compatible con Google Authenticator, Microsoft Authenticator y Authy.
 */
public final class TotpUtils {

    public static final String EMISOR_DEFAULT = "Banca Digital";
    public static final int DIGITOS = 6;
    public static final int PERIODO_SEGUNDOS = 30;
    public static final int VENTANA_PASOS = 1;

    private static final String BASE32_ALFABETO = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567";
    private static final int[] BASE32_TABLA = new int[128];
    private static final int TAMANO_SECRETO_BYTES = 20;
    private static final int MODULO_6_DIGITOS = 1_000_000;
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    static {
        Arrays.fill(BASE32_TABLA, -1);
        for (int i = 0; i < BASE32_ALFABETO.length(); i++) {
            BASE32_TABLA[BASE32_ALFABETO.charAt(i)] = i;
        }
    }

    private TotpUtils() {
    }

    public static String generarSecretoBase32() {
        byte[] bytes = new byte[TAMANO_SECRETO_BYTES];
        SECURE_RANDOM.nextBytes(bytes);
        return codificarBase32(bytes);
    }

    public static String codificarBase32(byte[] datos) {
        if (datos == null || datos.length == 0) {
            return "";
        }
        StringBuilder sb = new StringBuilder((datos.length * 8 + 4) / 5);
        int buffer = 0;
        int bitsEnBuffer = 0;
        for (byte b : datos) {
            buffer = (buffer << 8) | (b & 0xFF);
            bitsEnBuffer += 8;
            while (bitsEnBuffer >= 5) {
                int idx = (buffer >> (bitsEnBuffer - 5)) & 0x1F;
                sb.append(BASE32_ALFABETO.charAt(idx));
                bitsEnBuffer -= 5;
            }
        }
        if (bitsEnBuffer > 0) {
            int idx = (buffer << (5 - bitsEnBuffer)) & 0x1F;
            sb.append(BASE32_ALFABETO.charAt(idx));
        }
        return sb.toString();
    }

    public static byte[] decodificarBase32(String base32) {
        if (base32 == null) {
            throw new IllegalArgumentException("El secreto Base32 no puede ser nulo.");
        }
        String limpio = base32.trim()
                .replace(" ", "")
                .replace("-", "")
                .replace("=", "")
                .toUpperCase(Locale.ROOT);
        if (limpio.isEmpty()) {
            return new byte[0];
        }

        ByteArrayOutputStream out = new ByteArrayOutputStream((limpio.length() * 5) / 8);
        int buffer = 0;
        int bitsEnBuffer = 0;
        for (int i = 0; i < limpio.length(); i++) {
            char c = limpio.charAt(i);
            if (c >= BASE32_TABLA.length || BASE32_TABLA[c] == -1) {
                throw new IllegalArgumentException("Carácter Base32 inválido: " + c);
            }
            buffer = (buffer << 5) | BASE32_TABLA[c];
            bitsEnBuffer += 5;
            if (bitsEnBuffer >= 8) {
                out.write((buffer >> (bitsEnBuffer - 8)) & 0xFF);
                bitsEnBuffer -= 8;
            }
        }
        return out.toByteArray();
    }

    public static String generarCodigo(String secretoBase32, long step) {
        byte[] key = decodificarBase32(secretoBase32);
        if (key.length == 0) {
            throw new IllegalArgumentException("El secreto Base32 está vacío.");
        }
        byte[] counterBytes = ByteBuffer.allocate(8).putLong(step).array();
        byte[] hmac = calcularHmacSha1(key, counterBytes);

        int offset = hmac[hmac.length - 1] & 0x0F;
        int binary = ((hmac[offset] & 0x7F) << 24)
                | ((hmac[offset + 1] & 0xFF) << 16)
                | ((hmac[offset + 2] & 0xFF) << 8)
                | (hmac[offset + 3] & 0xFF);
        int otp = binary % MODULO_6_DIGITOS;
        return String.format(Locale.ROOT, "%0" + DIGITOS + "d", otp);
    }

    public static String generarCodigoActual(String secretoBase32) {
        return generarCodigoEnInstante(secretoBase32, Instant.now());
    }

    public static String generarCodigoEnInstante(String secretoBase32, Instant instante) {
        long step = instante.getEpochSecond() / PERIODO_SEGUNDOS;
        return generarCodigo(secretoBase32, step);
    }

    public static boolean verificarCodigo(String secretoBase32, String codigoIngresado) {
        return verificarCodigoEnInstante(secretoBase32, codigoIngresado, Instant.now());
    }

    public static boolean verificarCodigoEnInstante(String secretoBase32, String codigoIngresado, Instant instante) {
        if (secretoBase32 == null || secretoBase32.isBlank() || codigoIngresado == null) {
            return false;
        }
        String codigoLimpio = codigoIngresado.trim();
        if (!codigoLimpio.matches("^\\d{" + DIGITOS + "}$")) {
            return false;
        }

        byte[] codigoBytes = codigoLimpio.getBytes(StandardCharsets.UTF_8);
        long currentStep = instante.getEpochSecond() / PERIODO_SEGUNDOS;
        try {
            for (long offset = -VENTANA_PASOS; offset <= VENTANA_PASOS; offset++) {
                String esperado = generarCodigo(secretoBase32, currentStep + offset);
                if (MessageDigest.isEqual(esperado.getBytes(StandardCharsets.UTF_8), codigoBytes)) {
                    return true;
                }
            }
            return false;
        } catch (IllegalArgumentException ex) {
            return false;
        }
    }

    public static String generarOtpAuthUri(String emisor, String correo, String secretoBase32) {
        String emisorFinal = (emisor == null || emisor.isBlank()) ? EMISOR_DEFAULT : emisor.trim();
        String cuentaFinal = (correo == null || correo.isBlank()) ? "usuario" : correo.trim();
        String label = urlEncodePathPart(emisorFinal) + ":" + urlEncodePathPart(cuentaFinal);
        String issuerParam = URLEncoder.encode(emisorFinal, StandardCharsets.UTF_8).replace("+", "%20");
        String secretLimpio = secretoBase32.trim().replace(" ", "").toUpperCase(Locale.ROOT);
        return "otpauth://totp/" + label
                + "?secret=" + secretLimpio
                + "&issuer=" + issuerParam
                + "&algorithm=SHA1&digits=" + DIGITOS
                + "&period=" + PERIODO_SEGUNDOS;
    }

    public static String formatearClaveManual(String secretoBase32) {
        if (secretoBase32 == null || secretoBase32.isBlank()) {
            return "";
        }
        String limpio = secretoBase32.trim().replace(" ", "").toUpperCase(Locale.ROOT);
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < limpio.length(); i++) {
            if (i > 0 && i % 4 == 0) {
                sb.append(' ');
            }
            sb.append(limpio.charAt(i));
        }
        return sb.toString();
    }

    private static byte[] calcularHmacSha1(byte[] key, byte[] message) {
        try {
            Mac mac = Mac.getInstance("HmacSHA1");
            mac.init(new SecretKeySpec(key, "HmacSHA1"));
            return mac.doFinal(message);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Error calculando HMAC-SHA1 para TOTP", e);
        }
    }

    private static String urlEncodePathPart(String raw) {
        return URLEncoder.encode(raw, StandardCharsets.UTF_8)
                .replace("+", "%20")
                .replace("%40", "@");
    }
}
