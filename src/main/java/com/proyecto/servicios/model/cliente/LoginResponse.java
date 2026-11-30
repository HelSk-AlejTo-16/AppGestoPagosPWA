package com.proyecto.servicios.model.cliente;

public record LoginResponse(
        String token,
        String tipo,
        long expiraEnSegundos,
        String modoAcceso,
        boolean requiere2fa,
        boolean sesionActivaPrevia,
        String plataformaPrevia,
        String mensajeSesion,
        String codigoOtpSimulado,
        String metodo2fa,
        boolean requiereConfigurarTotp,
        String totpOtpAuthUri,
        String totpSecretoManual
) {
    public static LoginResponse para2fa(
            String ticketTemporal,
            long expiraEnSegundos,
            boolean sesionActivaPrevia,
            String plataformaPrevia,
            String codigoOtp
    ) {
        String mensaje = sesionActivaPrevia
                ? "Se requiere autenticación 2FA. Existe una sesión activa en " + plataformaPrevia + "."
                : "Se requiere autenticación de doble factor (2FA).";
        return new LoginResponse(
                ticketTemporal,
                "2FA_TICKET",
                expiraEnSegundos,
                "2FA_PENDING",
                true,
                sesionActivaPrevia,
                plataformaPrevia,
                mensaje,
                codigoOtp,
                "EMAIL",
                false,
                null,
                null
        );
    }

    public static LoginResponse para2faTotp(
            String ticketTemporal,
            long expiraEnSegundos,
            boolean sesionActivaPrevia,
            String plataformaPrevia
    ) {
        String mensaje = sesionActivaPrevia
                ? "Ingresa el código de tu app de autenticación. Existe una sesión activa en " + plataformaPrevia + "."
                : "Ingresa el código de 6 dígitos generado por tu app de autenticación.";
        return new LoginResponse(
                ticketTemporal,
                "2FA_TICKET",
                expiraEnSegundos,
                "2FA_PENDING",
                true,
                sesionActivaPrevia,
                plataformaPrevia,
                mensaje,
                null,
                "TOTP",
                false,
                null,
                null
        );
    }

    public static LoginResponse para2faTotpSetup(
            String ticketTemporal,
            long expiraEnSegundos,
            boolean sesionActivaPrevia,
            String plataformaPrevia,
            String otpAuthUri,
            String secretoManual
    ) {
        String mensaje = sesionActivaPrevia
                ? "Vincula tu app de autenticación para continuar. Existe una sesión activa en " + plataformaPrevia + "."
                : "Vincula tu app de autenticación (Google o Microsoft Authenticator) e ingresa el código generado.";
        return new LoginResponse(
                ticketTemporal,
                "2FA_TICKET",
                expiraEnSegundos,
                "2FA_PENDING",
                true,
                sesionActivaPrevia,
                plataformaPrevia,
                mensaje,
                null,
                "TOTP_SETUP",
                true,
                otpAuthUri,
                secretoManual
        );
    }

    public static LoginResponse exitoso(String token, long expiraEnSegundos, String modoAcceso) {
        return new LoginResponse(
                token,
                "Bearer",
                expiraEnSegundos,
                modoAcceso,
                false,
                false,
                null,
                "Sesión iniciada exitosamente.",
                null,
                "NONE",
                false,
                null,
                null
        );
    }
}
