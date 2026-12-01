package com.proyecto.servicios.entity.cliente;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.UuidGenerator;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.UUID;

@Entity
@Table(name = "usuarios")
@Getter
@Setter
public class Usuario {

    @Id
    @UuidGenerator
    @Column(name = "id_usuario", nullable = false, updatable = false)
    private UUID idUsuario;

    @OneToOne(optional = false)
    @JoinColumn(name = "persona_id", nullable = false, unique = true)
    private Cliente cliente;

    @Column(name = "fecha_creacion", nullable = false, updatable = false)
    private OffsetDateTime fechaCreacion;

    @Column(name = "fecha_actualizacion", nullable = false)
    private OffsetDateTime fechaActualizacion;

    @Column(name = "activo", nullable = false)
    private boolean activo = true;

    @Column(name = "correo", nullable = false, unique = true, length = 100)
    private String correo;

    @Column(name = "password", nullable = false, length = 255)
    private String password;

    @Column(name = "intentos_fallidos", nullable = false)
    private int intentosFallidos = 0;

    @Column(name = "fecha_bloqueo")
    private OffsetDateTime fechaBloqueo;

    @Column(name = "rol", nullable = false, length = 20)
    private String rol = "ROLE_USER";

    @Column(name = "codigo_2fa", length = 100)
    private String codigo2fa;

    @Column(name = "expiracion_2fa")
    private OffsetDateTime expiracion2fa;

    @Column(name = "totp_secret", length = 128)
    private String totpSecret;

    @Column(name = "totp_secret_pendiente", length = 128)
    private String totpSecretPendiente;

    @Column(name = "totp_habilitado", nullable = false)
    private boolean totpHabilitado = false;

    @Column(name = "totp_configurado_en")
    private OffsetDateTime totpConfiguradoEn;

    @Column(name = "metodo_2fa_preferido", nullable = false, length = 20)
    private String metodo2faPreferido = "TOTP";

    @Column(name = "id_sesion_activa", length = 100)
    private String idSesionActiva;

    @Column(name = "plataforma_activa", length = 20)
    private String plataformaActiva;

    @Column(name = "fecha_inicio_sesion")
    private OffsetDateTime fechaInicioSesion;

    @PrePersist
    void onCreate() {
        OffsetDateTime now = OffsetDateTime.now(ZoneOffset.UTC);
        fechaCreacion = now;
        fechaActualizacion = now;
    }

    @PreUpdate
    void onUpdate() {
        fechaActualizacion = OffsetDateTime.now(ZoneOffset.UTC);
    }
}
