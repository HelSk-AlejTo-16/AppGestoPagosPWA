package com.proyecto.servicios.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.util.List;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http,
                                                   AuthRateLimitFilter authRateLimitFilter,
                                                   JwtAuthenticationFilter jwtFilter,
                                                   SecurityErrorHandler securityErrorHandler)
            throws Exception {
        return http
                .cors(Customizer.withDefaults())
                .csrf(csrf -> csrf.disable())
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .headers(headers -> headers
                        .frameOptions(frame -> frame.deny())
                        .contentTypeOptions(Customizer.withDefaults())
                        .contentSecurityPolicy(csp -> csp
                                .policyDirectives("default-src 'self'; frame-ancestors 'none'; form-action 'self'"))
                        .httpStrictTransportSecurity(hsts -> hsts
                                .includeSubDomains(true)
                                .maxAgeInSeconds(31536000))
                        .referrerPolicy(referrer -> referrer
                                .policy(ReferrerPolicyHeaderWriter.ReferrerPolicy.STRICT_ORIGIN_WHEN_CROSS_ORIGIN)))
                .exceptionHandling(exceptions -> exceptions
                        .authenticationEntryPoint(securityErrorHandler)
                        .accessDeniedHandler(securityErrorHandler))
                .authorizeHttpRequests(authorize -> authorize
                        // Endpoints públicos
                        .requestMatchers(HttpMethod.POST, "/auth/login", "/auth/2fa/**", "/auth/password/**", "/clientes", "/clientes/disponibilidad").permitAll()
                        .requestMatchers(HttpMethod.GET, "/catalogos/**", "/productos/getServiceLogo", "/productos/servicios/*/logo").permitAll()
                        .requestMatchers("/swagger-ui/**", "/v3/api-docs/**", "/actuator/health").permitAll()

                        // Logout autenticado
                        .requestMatchers(HttpMethod.POST, "/auth/logout")
                        .hasAnyAuthority("ROLE_USER", "ROLE_ADMIN", "ROLE_RECOVERY")

                        // Perfil propio: la identidad sale del token (evita BOLA / IDOR)
                        .requestMatchers(HttpMethod.GET, "/usuarios/me")
                        .hasAnyAuthority("ROLE_USER", "ROLE_ADMIN", "ROLE_RECOVERY")
                        .requestMatchers(HttpMethod.PUT, "/usuarios/me/reactivar").hasAuthority("ROLE_RECOVERY")
                        .requestMatchers("/usuarios/me", "/usuarios/me/password", "/usuarios/me/totp/**")
                        .hasAnyAuthority("ROLE_USER", "ROLE_ADMIN")
                        .requestMatchers("/clientes/me").hasAnyAuthority("ROLE_USER", "ROLE_ADMIN")

                        // Consultas y gestión administrativa (SOLO ROLE_ADMIN)
                        .requestMatchers(HttpMethod.POST, "/clientes/buscar").hasAuthority("ROLE_ADMIN")
                        .requestMatchers("/admin/**").hasAuthority("ROLE_ADMIN")

                        // Cuentas: cada usuario solo ve las suyas (se filtra en el servicio); admin ve todas
                        .requestMatchers(HttpMethod.POST, "/cuentas/buscar", "/cuentas/saldo", "/cuentas/depositar")
                        .hasAnyAuthority("ROLE_USER", "ROLE_ADMIN")

                        // Pagos de servicios y recargas: transacciones y consulta de historial
                        .requestMatchers(HttpMethod.POST, "/pagos/**")
                        .hasAnyAuthority("ROLE_USER", "ROLE_ADMIN")

                        .anyRequest().hasAnyAuthority("ROLE_USER", "ROLE_ADMIN"))
                .addFilterBefore(authRateLimitFilter, UsernamePasswordAuthenticationFilter.class)
                .addFilterBefore(jwtFilter, UsernamePasswordAuthenticationFilter.class)
                .build();
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration configuration = new CorsConfiguration();
        configuration.setAllowedOriginPatterns(List.of("*"));
        configuration.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE", "OPTIONS", "PATCH"));
        configuration.setAllowedHeaders(List.of("*"));
        configuration.setExposedHeaders(List.of("Authorization"));
        configuration.setAllowCredentials(true);
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", configuration);
        return source;
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }
}
