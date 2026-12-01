package com.proyecto.servicios.service.Impl;

import com.proyecto.servicios.entity.cliente.Usuario;
import com.proyecto.servicios.exception.AccesoNoAutorizadoException;
import com.proyecto.servicios.exception.ErrorValidacionException;
import com.proyecto.servicios.exception.RecursoNoEncontradoException;
import com.proyecto.servicios.model.cliente.Metodo2faRequest;
import com.proyecto.servicios.model.cliente.PasswordUpdateRequest;
import com.proyecto.servicios.model.cliente.PasswordPolicy;
import com.proyecto.servicios.model.cliente.TotpConfirmarRequest;
import com.proyecto.servicios.model.cliente.TotpIniciarRequest;
import com.proyecto.servicios.model.cliente.TotpSetupResponse;
import com.proyecto.servicios.model.cliente.UsuarioResponse;
import com.proyecto.servicios.repositorys.cliente.UsuarioRepository;
import com.proyecto.servicios.service.UsuarioService;
import com.proyecto.servicios.service.ClienteService;
import com.proyecto.servicios.util.TotpUtils;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.UUID;

@Service
@Transactional
public class UsuarioServiceImpl implements UsuarioService {

    private final UsuarioRepository usuarioRepository;
    private final PasswordEncoder passwordEncoder;
    private final ClienteService clienteService;

    public UsuarioServiceImpl(UsuarioRepository usuarioRepository,
                              PasswordEncoder passwordEncoder,
                              ClienteService clienteService) {
        this.usuarioRepository = usuarioRepository;
        this.passwordEncoder = passwordEncoder;
        this.clienteService = clienteService;
    }

    @Override
    @Transactional(readOnly = true)
    public UsuarioResponse obtenerPorId(UUID id, String correoAutenticado) {
        return toResponse(obtenerUsuarioPropio(id, correoAutenticado, true));
    }

    @Override
    @Transactional(readOnly = true)
    public UsuarioResponse obtenerMiUsuario(String correoAutenticado) {
        Usuario usuario = usuarioRepository.findByCorreoIgnoreCase(correoAutenticado)
                .orElseThrow(() -> new RecursoNoEncontradoException(
                        "USUARIO_NO_ENCONTRADO", "No se encontró el usuario solicitado."));
        return toResponse(usuario);
    }

    @Override
    public UsuarioResponse actualizarPassword(UUID id, String correoAutenticado, PasswordUpdateRequest request) {
        if (!PasswordPolicy.compatibleConBcrypt(request.passwordNueva())) {
            throw new ErrorValidacionException("La contraseña excede la longitud máxima permitida.");
        }
        Usuario usuario = obtenerUsuarioPropio(id, correoAutenticado, false);
        if (!passwordEncoder.matches(request.passwordActual(), usuario.getPassword())) {
            throw new AccesoNoAutorizadoException(
                    "CREDENCIALES_INVALIDAS", "La contraseña actual es incorrecta.", 401
            );
        }
        usuario.setPassword(passwordEncoder.encode(request.passwordNueva()));
        return toResponse(usuarioRepository.save(usuario));
    }

    @Override
    public void desactivarPropio(UUID id, String correoAutenticado) {
        Usuario usuario = obtenerUsuarioPropio(id, correoAutenticado, false);
        usuario.setActivo(false);
        usuarioRepository.save(usuario);
    }

    @Override
    public UsuarioResponse reactivarPropio(UUID id, String correoAutenticado) {
        Usuario usuario = obtenerUsuarioPropio(id, correoAutenticado, true);
        if (!usuario.getCliente().isActivo()) {
            clienteService.reactivar(usuario.getCliente().getIdPersona());
        }
        usuario.setActivo(true);
        return toResponse(usuarioRepository.save(usuario));
    }

    @Override
    public UsuarioResponse actualizarMiPassword(String correoAutenticado, PasswordUpdateRequest request) {
        return actualizarPassword(idDe(correoAutenticado), correoAutenticado, request);
    }

    @Override
    public void desactivarMiUsuario(String correoAutenticado) {
        desactivarPropio(idDe(correoAutenticado), correoAutenticado);
    }

    @Override
    public UsuarioResponse reactivarMiUsuario(String correoAutenticado) {
        return reactivarPropio(idDe(correoAutenticado), correoAutenticado);
    }

    @Override
    public TotpSetupResponse iniciarReconfiguracionTotp(String correoAutenticado, TotpIniciarRequest request) {
        Usuario usuario = usuarioRepository.findByCorreoIgnoreCase(correoAutenticado)
                .orElseThrow(() -> new RecursoNoEncontradoException(
                        "USUARIO_NO_ENCONTRADO", "No se encontró el usuario solicitado."));

        if (!usuario.isActivo() || (usuario.getCliente() != null && !usuario.getCliente().isActivo())) {
            throw new AccesoNoAutorizadoException(
                    "USUARIO_INACTIVO", "Un usuario inactivo no puede realizar esta operación.", 403
            );
        }

        if (!passwordEncoder.matches(request.passwordActual(), usuario.getPassword())) {
            throw new AccesoNoAutorizadoException(
                    "CREDENCIALES_INVALIDAS", "La contraseña actual es incorrecta.", 401
            );
        }

        String nuevoSecreto = TotpUtils.generarSecretoBase32();
        usuario.setTotpSecretPendiente(nuevoSecreto);
        usuarioRepository.save(usuario);

        return new TotpSetupResponse(
                TotpUtils.formatearClaveManual(nuevoSecreto),
                TotpUtils.generarOtpAuthUri(TotpUtils.EMISOR_DEFAULT, usuario.getCorreo(), nuevoSecreto),
                TotpUtils.EMISOR_DEFAULT,
                usuario.getCorreo(),
                usuario.isTotpHabilitado()
        );
    }

    @Override
    public UsuarioResponse confirmarReconfiguracionTotp(String correoAutenticado, TotpConfirmarRequest request) {
        Usuario usuario = usuarioRepository.findByCorreoIgnoreCase(correoAutenticado)
                .orElseThrow(() -> new RecursoNoEncontradoException(
                        "USUARIO_NO_ENCONTRADO", "No se encontró el usuario solicitado."));

        if (!usuario.isActivo() || (usuario.getCliente() != null && !usuario.getCliente().isActivo())) {
            throw new AccesoNoAutorizadoException(
                    "USUARIO_INACTIVO", "Un usuario inactivo no puede realizar esta operación.", 403
            );
        }

        String secretoPendiente = usuario.getTotpSecretPendiente();
        if (secretoPendiente == null || secretoPendiente.isBlank()) {
            throw new ErrorValidacionException(
                    "No hay una vinculación pendiente de app autenticadora. Inicia el proceso nuevamente.");
        }

        if (!TotpUtils.verificarCodigo(secretoPendiente, request.codigoTotp())) {
            throw new AccesoNoAutorizadoException(
                    "CODIGO_INVALIDO",
                    "El código de la app de autenticación es incorrecto o ha expirado.",
                    400
            );
        }

        usuario.setTotpSecret(secretoPendiente);
        usuario.setTotpSecretPendiente(null);
        usuario.setTotpHabilitado(true);
        usuario.setTotpConfiguradoEn(OffsetDateTime.now(ZoneOffset.UTC));
        return toResponse(usuarioRepository.save(usuario));
    }

    @Override
    public UsuarioResponse actualizarMetodo2faPreferido(String correoAutenticado, Metodo2faRequest request) {
        Usuario usuario = usuarioRepository.findByCorreoIgnoreCase(correoAutenticado)
                .orElseThrow(() -> new RecursoNoEncontradoException(
                        "USUARIO_NO_ENCONTRADO", "No se encontró el usuario solicitado."));

        if (!usuario.isActivo() || (usuario.getCliente() != null && !usuario.getCliente().isActivo())) {
            throw new AccesoNoAutorizadoException(
                    "USUARIO_INACTIVO", "Un usuario inactivo no puede realizar esta operación.", 403
            );
        }

        usuario.setMetodo2faPreferido(request.normalizado());
        return toResponse(usuarioRepository.save(usuario));
    }

    private UUID idDe(String correoAutenticado) {
        return usuarioRepository.findByCorreoIgnoreCase(correoAutenticado)
                .map(Usuario::getIdUsuario)
                .orElseThrow(() -> new RecursoNoEncontradoException(
                        "USUARIO_NO_ENCONTRADO", "No se encontró el usuario solicitado."));
    }

    private Usuario obtenerUsuarioPropio(UUID id, String correoAutenticado, boolean permitirInactivo) {
        Usuario usuario = usuarioRepository.findByIdUsuario(id)
                .orElseThrow(() -> new RecursoNoEncontradoException(
                        "USUARIO_NO_ENCONTRADO", "No se encontró el usuario solicitado."));
        if (!usuario.getCorreo().equalsIgnoreCase(correoAutenticado)) {
            throw new AccessDeniedException("Solo puede consultar o modificar sus propios datos.");
        }
        if (!permitirInactivo && (!usuario.isActivo() || !usuario.getCliente().isActivo())) {
            throw new AccesoNoAutorizadoException(
                    "USUARIO_INACTIVO", "Un usuario inactivo no puede realizar esta operación.", 403
            );
        }
        return usuario;
    }

    private UsuarioResponse toResponse(Usuario usuario) {
        return new UsuarioResponse(
                usuario.getIdUsuario(),
                usuario.getCliente() != null ? usuario.getCliente().getIdPersona() : null,
                usuario.getCorreo(),
                usuario.getRol() != null ? usuario.getRol() : "ROLE_USER",
                usuario.isActivo(),
                usuario.getFechaCreacion(),
                usuario.getFechaActualizacion(),
                usuario.isTotpHabilitado(),
                usuario.getMetodo2faPreferido() != null ? usuario.getMetodo2faPreferido() : "TOTP"
        );
    }
}
