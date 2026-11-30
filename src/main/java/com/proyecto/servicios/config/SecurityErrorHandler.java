package com.proyecto.servicios.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.proyecto.servicios.model.GenericResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

/**
 * Los errores 401/403 los produce Spring Security antes de llegar al {@code @RestControllerAdvice};
 * este componente los entrega con la misma estructura {@link GenericResponse} que el resto de la API.
 */
@Component
public class SecurityErrorHandler implements AuthenticationEntryPoint, AccessDeniedHandler {

    private final ObjectMapper objectMapper;

    public SecurityErrorHandler(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    @Override
    public void commence(HttpServletRequest request, HttpServletResponse response,
                         AuthenticationException authException) throws IOException {
        escribir(response, HttpStatus.UNAUTHORIZED,
                "Se cerró tu sesión. Por favor, vuelve a iniciar sesión.");
    }

    @Override
    public void handle(HttpServletRequest request, HttpServletResponse response,
                       AccessDeniedException accessDeniedException) throws IOException {
        escribir(response, HttpStatus.FORBIDDEN, "No tienes permiso para acceder a esta sección.");
    }

    public void escribirSesionInvalida(HttpServletResponse response, String plataformaActiva) throws IOException {
        String mensaje = "Se cerró tu sesión porque iniciaste sesión en otro dispositivo";
        if (plataformaActiva != null && !plataformaActiva.isBlank()) {
            mensaje += " (" + plataformaActiva + ").";
        } else {
            mensaje += ".";
        }
        escribir(response, HttpStatus.UNAUTHORIZED, mensaje);
    }

    public void escribirDemasiadasSolicitudes(HttpServletResponse response, String mensaje) throws IOException {
        escribir(response, HttpStatus.TOO_MANY_REQUESTS, mensaje);
    }

    private void escribir(HttpServletResponse response, HttpStatus status, String mensaje) throws IOException {
        GenericResponse cuerpo = new GenericResponse();
        cuerpo.setCodigo(status.value());
        cuerpo.setMensaje(mensaje);
        response.setStatus(status.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        objectMapper.writeValue(response.getWriter(), cuerpo);
    }
}

