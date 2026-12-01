package com.proyecto.servicios.service;

import com.proyecto.servicios.util.InputSanitizer;
import jakarta.mail.internet.MimeMessage;
import lombok.extern.slf4j.Slf4j;
import org.json.JSONArray;
import org.json.JSONObject;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

@Slf4j
@Service
public class EmailService {

    private final JavaMailSender mailSender;
    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(8))
            .build();

    @Value("${spring.mail.username:}")
    private String mailUsername;

    @Value("${spring.mail.password:}")
    private String mailPassword;

    @Value("${BREVO_API_KEY:}")
    private String brevoApiKey;

    @Value("${MAIL_FROM:}")
    private String mailFrom;

    public EmailService(ObjectProvider<JavaMailSender> mailSenderProvider) {
        this.mailSender = mailSenderProvider.getIfAvailable();
    }

    public boolean enviarCodigo2fa(String destinatario, String codigoOtp, String plataforma) {
        String asunto = "Código de verificación 2FA: " + codigoOtp + " - Banca Digital";
        String html = construirPlantillaHtml2fa(codigoOtp, plataforma);
        return enviarCorreoHtml(destinatario, asunto, html, "2FA (plataforma=" + plataforma + ")");
    }

    public boolean enviarCodigoConfirmacionCuenta(String destinatario, String nombre, String codigoOtp) {
        String asunto = "Confirma tu nueva cuenta bancaria: " + codigoOtp + " - Banca Digital";
        String html = construirPlantillaHtmlConfirmacionCuenta(nombre, codigoOtp);
        return enviarCorreoHtml(destinatario, asunto, html, "confirmación de cuenta");
    }

    public boolean enviarCodigoRecuperacionPassword(String destinatario, String nombre, String codigoOtp) {
        String asunto = "Restablecer contraseña: " + codigoOtp + " - Banca Digital";
        String html = construirPlantillaHtmlRecuperacion(nombre, codigoOtp);
        return enviarCorreoHtml(destinatario, asunto, html, "recuperación de contraseña");
    }

    public boolean enviarTicketCompra(
            String destinatario,
            String nombreTitular,
            String tipoOperacion,
            String servicio,
            String producto,
            String referenciaEnmascarada,
            BigDecimal monto,
            String upc,
            String folioGestoPago,
            String folioAutorizacion,
            String cuentaEnmascarada,
            BigDecimal saldoRestante,
            OffsetDateTime fechaOperacion
    ) {
        return enviarTicketCompra(
                destinatario,
                nombreTitular,
                tipoOperacion,
                servicio,
                producto,
                referenciaEnmascarada,
                monto,
                upc,
                folioGestoPago,
                folioAutorizacion,
                cuentaEnmascarada,
                saldoRestante,
                fechaOperacion,
                null
        );
    }

    public boolean enviarTicketCompra(
            String destinatario,
            String nombreTitular,
            String tipoOperacion,
            String servicio,
            String producto,
            String referenciaEnmascarada,
            BigDecimal monto,
            String upc,
            String folioGestoPago,
            String folioAutorizacion,
            String cuentaEnmascarada,
            BigDecimal saldoRestante,
            OffsetDateTime fechaOperacion,
            String legend
    ) {
        String montoFmt = (monto != null ? monto : BigDecimal.ZERO)
                .setScale(2, RoundingMode.HALF_UP)
                .toPlainString();
        String tipo = (tipoOperacion == null || tipoOperacion.isBlank()) ? "Compra" : tipoOperacion.trim();
        String serv = (servicio == null || servicio.isBlank()) ? "Servicio" : servicio.trim();
        String asunto = "Comprobante de " + tipo + " - " + serv + " ($" + montoFmt + " MXN) - Banca Digital";
        String html = construirPlantillaHtmlTicketCompra(
                nombreTitular,
                tipo,
                serv,
                producto,
                referenciaEnmascarada,
                montoFmt,
                upc,
                folioGestoPago,
                folioAutorizacion,
                cuentaEnmascarada,
                saldoRestante,
                fechaOperacion,
                legend
        );
        return enviarCorreoHtml(destinatario, asunto, html, "ticket de compra");
    }

    private boolean enviarCorreoHtml(String destinatario, String asunto, String contenidoHtml, String contextoLog) {
        String destinatarioSeguro = InputSanitizer.sanitizarTexto(destinatario);
        String asuntoSeguro = InputSanitizer.sanitizarTexto(asunto);
        if (destinatarioSeguro == null || destinatarioSeguro.isBlank()) {
            return false;
        }

        // Prioridad 1: API HTTP de Brevo (puerto 443 HTTPS, ideal para Render Free donde SMTP 587 está bloqueado)
        if (brevoApiKey != null && !brevoApiKey.isBlank()) {
            String remitente = (mailFrom != null && !mailFrom.isBlank()) ? mailFrom.trim() : mailUsername;
            if (remitente != null && !remitente.isBlank()) {
                if (enviarPorBrevoApi(remitente, destinatarioSeguro, asuntoSeguro, contenidoHtml, contextoLog)) {
                    return true;
                }
            } else {
                log.warn("BREVO_API_KEY configurada pero falta MAIL_FROM o MAIL_USERNAME como correo remitente.");
            }
        }

        // Prioridad 2: SMTP estándar (Gmail / Brevo puerto 2525 / Mailjet)
        if (mailSender == null || mailUsername == null || mailUsername.isBlank()
                || mailPassword == null || mailPassword.isBlank()) {
            log.warn("Credenciales de correo no configuradas (BREVO_API_KEY o MAIL_USERNAME / MAIL_PASSWORD). "
                    + "Se omite el envío real de correo de {} para {}.",
                    contextoLog, InputSanitizer.sanitizarParaLog(destinatarioSeguro));
            return false;
        }

        try {
            String remitente = (mailFrom != null && !mailFrom.isBlank()) ? mailFrom.trim() : mailUsername;
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");

            helper.setFrom(remitente, "Banca Digital GestoPago");
            helper.setTo(destinatarioSeguro);
            helper.setSubject(asuntoSeguro);
            helper.setText(contenidoHtml, true);

            mailSender.send(message);
            log.info("Correo SMTP de {} enviado exitosamente a {}",
                    contextoLog, InputSanitizer.sanitizarParaLog(destinatarioSeguro));
            return true;
        } catch (Exception e) {
            log.warn("No se pudo enviar el correo SMTP de {} a {} ({}): {}",
                    contextoLog, InputSanitizer.sanitizarParaLog(destinatarioSeguro),
                    e.getClass().getSimpleName(), e.getMessage());
            return false;
        }
    }

    private boolean enviarPorBrevoApi(String remitente, String destinatario, String asunto,
                                      String contenidoHtml, String contextoLog) {
        try {
            JSONObject payload = new JSONObject()
                    .put("sender", new JSONObject()
                            .put("name", "Banca Digital GestoPago")
                            .put("email", remitente))
                    .put("to", new JSONArray().put(new JSONObject().put("email", destinatario)))
                    .put("subject", asunto)
                    .put("htmlContent", contenidoHtml);

            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create("https://api.brevo.com/v3/smtp/email"))
                    .timeout(Duration.ofSeconds(10))
                    .header("accept", "application/json")
                    .header("content-type", "application/json")
                    .header("api-key", brevoApiKey.trim())
                    .POST(HttpRequest.BodyPublishers.ofString(payload.toString()))
                    .build();

            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() >= 200 && response.statusCode() < 300) {
                log.info("Correo Brevo HTTPS de {} enviado exitosamente a {}", contextoLog, destinatario);
                return true;
            }
            String cuerpo = response.body() == null ? "" : response.body();
            log.warn("Brevo API respondió HTTP {} al enviar correo de {} a {}. Detalle: {}",
                    response.statusCode(), contextoLog, destinatario,
                    InputSanitizer.sanitizarParaLog(cuerpo));
            return false;
        } catch (Exception e) {
            log.warn("Fallo al enviar correo por Brevo API de {} a {} ({}): {}",
                    contextoLog, destinatario, e.getClass().getSimpleName(), e.getMessage());
            return false;
        }
    }

    private String construirPlantillaHtml2fa(String codigoOtp, String plataforma) {
        String plat = InputSanitizer.escaparHtml(
                (plataforma == null || plataforma.isBlank()) ? "APLICACIÓN" : plataforma.trim()
        );
        String otpSeguro = InputSanitizer.escaparHtml(codigoOtp);
        return """
                <div style="font-family: Arial, sans-serif; background-color: #f4f7fb; padding: 24px;">
                  <div style="max-width: 520px; margin: 0 auto; background: #ffffff; border-radius: 12px; padding: 28px; border: 1px solid #e3e8ee;">
                    <h2 style="color: #0a2540; margin-top: 0;">Verificación de Seguridad 2FA</h2>
                    <p style="color: #425466; font-size: 14px; line-height: 1.5;">
                      Recibimos una solicitud de inicio de sesión en <strong>Banca Digital GestoPago</strong> desde la plataforma:
                      <strong>%s</strong>.
                    </p>
                    <div style="margin: 22px 0; padding: 16px; background: #f0f5ff; border: 1px dashed #0066ff; border-radius: 10px; text-align: center;">
                      <span style="display: block; font-size: 12px; color: #697386; margin-bottom: 6px;">TU CÓDIGO DE VERIFICACIÓN</span>
                      <span style="font-size: 32px; font-weight: bold; letter-spacing: 6px; color: #0a2540;">%s</span>
                    </div>
                    <p style="color: #425466; font-size: 13px; line-height: 1.5;">
                      Este código es de un solo uso y tiene una vigencia de <strong>5 minutos</strong>.
                    </p>
                    <p style="color: #8792a2; font-size: 12px; margin-bottom: 0;">
                      Si no solicitaste este acceso, ignora este correo y cambia tu contraseña inmediatamente.
                    </p>
                  </div>
                </div>
                """.formatted(plat, otpSeguro);
    }

    private String construirPlantillaHtmlConfirmacionCuenta(String nombre, String codigoOtp) {
        String titular = InputSanitizer.escaparHtml(
                (nombre == null || nombre.isBlank()) ? "Cliente" : nombre.trim()
        );
        String otpSeguro = InputSanitizer.escaparHtml(codigoOtp);
        return """
                <div style="font-family: Arial, sans-serif; background-color: #f4f7fb; padding: 24px;">
                  <div style="max-width: 520px; margin: 0 auto; background: #ffffff; border-radius: 12px; padding: 28px; border: 1px solid #e3e8ee;">
                    <h2 style="color: #0a2540; margin-top: 0;">Confirma tu Cuenta Bancaria</h2>
                    <p style="color: #425466; font-size: 14px; line-height: 1.5;">
                      Hola <strong>%s</strong>, gracias por registrarte en <strong>Banca Digital GestoPago</strong>.
                      Ingresa la siguiente clave en la pantalla de confirmación para activar tu cuenta:
                    </p>
                    <div style="margin: 22px 0; padding: 16px; background: #f0f5ff; border: 1px dashed #0066ff; border-radius: 10px; text-align: center;">
                      <span style="display: block; font-size: 12px; color: #697386; margin-bottom: 6px;">CLAVE DE CONFIRMACIÓN</span>
                      <span style="font-size: 32px; font-weight: bold; letter-spacing: 6px; color: #0a2540;">%s</span>
                    </div>
                    <p style="color: #425466; font-size: 13px; line-height: 1.5;">
                      Esta clave es de un solo uso y tiene una vigencia de <strong>5 minutos</strong>.
                    </p>
                    <p style="color: #8792a2; font-size: 12px; margin-bottom: 0;">
                      Si no creaste esta cuenta, puedes ignorar este mensaje de forma segura.
                    </p>
                  </div>
                </div>
                """.formatted(titular, otpSeguro);
    }

    private String construirPlantillaHtmlRecuperacion(String nombre, String codigoOtp) {
        String titular = InputSanitizer.escaparHtml(
                (nombre == null || nombre.isBlank()) ? "Cliente" : nombre.trim()
        );
        String otpSeguro = InputSanitizer.escaparHtml(codigoOtp);
        return """
                <div style="font-family: Arial, sans-serif; background-color: #f4f7fb; padding: 24px;">
                  <div style="max-width: 520px; margin: 0 auto; background: #ffffff; border-radius: 12px; padding: 28px; border: 1px solid #e3e8ee;">
                    <h2 style="color: #0a2540; margin-top: 0;">Recuperación de Contraseña</h2>
                    <p style="color: #425466; font-size: 14px; line-height: 1.5;">
                      Hola <strong>%s</strong>, recibimos una solicitud para restablecer la contraseña de tu cuenta en
                      <strong>Banca Digital GestoPago</strong>.
                    </p>
                    <div style="margin: 22px 0; padding: 16px; background: #f0f5ff; border: 1px dashed #0066ff; border-radius: 10px; text-align: center;">
                      <span style="display: block; font-size: 12px; color: #697386; margin-bottom: 6px;">CÓDIGO DE RECUPERACIÓN</span>
                      <span style="font-size: 32px; font-weight: bold; letter-spacing: 6px; color: #0a2540;">%s</span>
                    </div>
                    <p style="color: #425466; font-size: 13px; line-height: 1.5;">
                      Este código es de un solo uso y tiene una vigencia de <strong>5 minutos</strong>.
                    </p>
                    <p style="color: #8792a2; font-size: 12px; margin-bottom: 0;">
                      Si no solicitaste el cambio de contraseña, ignora este correo y protege tu acceso.
                    </p>
                  </div>
                </div>
                """.formatted(titular, otpSeguro);
    }

    private String construirPlantillaHtmlTicketCompra(
            String nombreTitular,
            String tipoOperacion,
            String servicio,
            String producto,
            String referenciaEnmascarada,
            String montoFmt,
            String upc,
            String folioGestoPago,
            String folioAutorizacion,
            String cuentaEnmascarada,
            BigDecimal saldoRestante,
            OffsetDateTime fechaOperacion,
            String legend
    ) {
        String titular = InputSanitizer.escaparHtml(
                (nombreTitular == null || nombreTitular.isBlank()) ? "Cliente" : nombreTitular.trim()
        );
        String tipo = InputSanitizer.escaparHtml(tipoOperacion);
        String serv = InputSanitizer.escaparHtml(servicio);
        String prod = InputSanitizer.escaparHtml(
                (producto == null || producto.isBlank()) ? servicio : producto.trim()
        );
        String ref = InputSanitizer.escaparHtml(
                (referenciaEnmascarada == null || referenciaEnmascarada.isBlank()) ? "N/D" : referenciaEnmascarada.trim()
        );
        String cuenta = InputSanitizer.escaparHtml(
                (cuentaEnmascarada == null || cuentaEnmascarada.isBlank()) ? "N/D" : cuentaEnmascarada.trim()
        );
        String upcSeg = InputSanitizer.escaparHtml((upc == null || upc.isBlank()) ? "N/D" : upc.trim());
        String folioGp = InputSanitizer.escaparHtml(
                (folioGestoPago == null || folioGestoPago.isBlank()) ? "No aplica" : folioGestoPago.trim()
        );
        String folioAuth = InputSanitizer.escaparHtml(
                (folioAutorizacion == null || folioAutorizacion.isBlank()) ? "No aplica" : folioAutorizacion.trim()
        );
        String saldoFmt = (saldoRestante != null ? saldoRestante : BigDecimal.ZERO)
                .setScale(2, RoundingMode.HALF_UP)
                .toPlainString();
        OffsetDateTime fechaRef = fechaOperacion != null ? fechaOperacion : OffsetDateTime.now(ZoneId.of("America/Mexico_City"));
        String fechaFmt = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss")
                .format(fechaRef.atZoneSameInstant(ZoneId.of("America/Mexico_City")));
        String legendLimpia = legend == null ? "" : legend.replaceAll("\\s+", " ").trim();
        String bloqueLegend = legendLimpia.isEmpty()
                ? ""
                : """
                    <div style="margin-top: 16px; padding: 14px; background: #f8fafc; border: 1px solid #dbe3ee; border-left: 4px solid #0066ff; border-radius: 8px;">
                      <span style="display: block; font-size: 11px; font-weight: bold; color: #0a2540; text-transform: uppercase; letter-spacing: 0.5px; margin-bottom: 4px;">Leyenda / Información del Servicio</span>
                      <span style="display: block; font-size: 12.5px; color: #425466; line-height: 1.5;">%s</span>
                    </div>
                  """.formatted(InputSanitizer.escaparHtml(legendLimpia));

        return """
                <div style="font-family: Arial, sans-serif; background-color: #f4f7fb; padding: 24px;">
                  <div style="max-width: 560px; margin: 0 auto; background: #ffffff; border-radius: 14px; padding: 28px; border: 1px solid #e3e8ee;">
                    <div style="text-align: center; margin-bottom: 18px;">
                      <span style="display: inline-block; background: #e6f9f3; color: #00875a; font-size: 12px; font-weight: bold; padding: 6px 14px; border-radius: 999px;">OPERACIÓN EXITOSA</span>
                      <h2 style="color: #0a2540; margin: 12px 0 4px 0;">Ticket Digital de Compra</h2>
                      <p style="color: #697386; font-size: 13px; margin: 0;">Comprobante electrónico emitido por Banca Digital GestoPago</p>
                    </div>
                    <div style="margin: 18px 0; padding: 16px; background: #f0f5ff; border: 1px dashed #0066ff; border-radius: 12px; text-align: center;">
                      <span style="display: block; font-size: 12px; color: #697386; margin-bottom: 4px;">IMPORTE TOTAL</span>
                      <span style="font-size: 30px; font-weight: bold; color: #0a2540;">$%s MXN</span>
                    </div>
                    <p style="color: #425466; font-size: 13.5px; line-height: 1.5;">
                      Hola <strong>%s</strong>, tu operación fue aprobada. Conserva este ticket para cualquier aclaración:
                    </p>
                    <table style="width: 100%%; border-collapse: collapse; font-size: 13px; color: #0a2540; margin-top: 10px;">
                      <tr><td style="padding: 8px 0; color: #697386; border-bottom: 1px solid #eef2f6;">Tipo de operación</td><td style="padding: 8px 0; text-align: right; font-weight: bold; border-bottom: 1px solid #eef2f6;">%s</td></tr>
                      <tr><td style="padding: 8px 0; color: #697386; border-bottom: 1px solid #eef2f6;">Servicio / Compañía</td><td style="padding: 8px 0; text-align: right; font-weight: bold; border-bottom: 1px solid #eef2f6;">%s</td></tr>
                      <tr><td style="padding: 8px 0; color: #697386; border-bottom: 1px solid #eef2f6;">Producto / Concepto</td><td style="padding: 8px 0; text-align: right; font-weight: bold; border-bottom: 1px solid #eef2f6;">%s</td></tr>
                      <tr><td style="padding: 8px 0; color: #697386; border-bottom: 1px solid #eef2f6;">Referencia / Celular</td><td style="padding: 8px 0; text-align: right; font-weight: bold; border-bottom: 1px solid #eef2f6;">%s</td></tr>
                      <tr><td style="padding: 8px 0; color: #697386; border-bottom: 1px solid #eef2f6;">Cuenta de cargo</td><td style="padding: 8px 0; text-align: right; font-weight: bold; border-bottom: 1px solid #eef2f6;">%s</td></tr>
                      <tr><td style="padding: 8px 0; color: #697386; border-bottom: 1px solid #eef2f6;">Código UPC</td><td style="padding: 8px 0; text-align: right; font-weight: bold; border-bottom: 1px solid #eef2f6;">%s</td></tr>
                      <tr><td style="padding: 8px 0; color: #697386; border-bottom: 1px solid #eef2f6;">Folio GestoPago</td><td style="padding: 8px 0; text-align: right; font-weight: bold; border-bottom: 1px solid #eef2f6;">%s</td></tr>
                      <tr><td style="padding: 8px 0; color: #697386; border-bottom: 1px solid #eef2f6;">Folio de autorización</td><td style="padding: 8px 0; text-align: right; font-weight: bold; border-bottom: 1px solid #eef2f6;">%s</td></tr>
                      <tr><td style="padding: 8px 0; color: #697386; border-bottom: 1px solid #eef2f6;">Fecha y hora (CDMX)</td><td style="padding: 8px 0; text-align: right; font-weight: bold; border-bottom: 1px solid #eef2f6;">%s</td></tr>
                      <tr><td style="padding: 8px 0; color: #697386;">Saldo disponible restante</td><td style="padding: 8px 0; text-align: right; font-weight: bold; color: #00875a;">$%s MXN</td></tr>
                    </table>
                    %s
                    <p style="color: #8792a2; font-size: 12px; margin-top: 18px; margin-bottom: 0; text-align: center;">
                      Este correo es un comprobante automático. Si no reconoces este movimiento, comunícate de inmediato con soporte.
                    </p>
                  </div>
                </div>
                """.formatted(
                InputSanitizer.escaparHtml(montoFmt),
                titular,
                tipo,
                serv,
                prod,
                ref,
                cuenta,
                upcSeg,
                folioGp,
                folioAuth,
                InputSanitizer.escaparHtml(fechaFmt),
                InputSanitizer.escaparHtml(saldoFmt),
                bloqueLegend
        );
    }
}
