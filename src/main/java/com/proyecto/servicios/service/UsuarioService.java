package com.proyecto.servicios.service;

import com.proyecto.servicios.model.cliente.Metodo2faRequest;
import com.proyecto.servicios.model.cliente.PasswordUpdateRequest;
import com.proyecto.servicios.model.cliente.TotpConfirmarRequest;
import com.proyecto.servicios.model.cliente.TotpIniciarRequest;
import com.proyecto.servicios.model.cliente.TotpSetupResponse;
import com.proyecto.servicios.model.cliente.UsuarioResponse;

import java.util.UUID;

public interface UsuarioService {

    UsuarioResponse obtenerPorId(UUID id, String correoAutenticado);

    UsuarioResponse obtenerMiUsuario(String correoAutenticado);

    UsuarioResponse actualizarPassword(UUID id, String correoAutenticado, PasswordUpdateRequest request);

    void desactivarPropio(UUID id, String correoAutenticado);

    UsuarioResponse reactivarPropio(UUID id, String correoAutenticado);

    UsuarioResponse actualizarMiPassword(String correoAutenticado, PasswordUpdateRequest request);

    void desactivarMiUsuario(String correoAutenticado);

    UsuarioResponse reactivarMiUsuario(String correoAutenticado);

    TotpSetupResponse iniciarReconfiguracionTotp(String correoAutenticado, TotpIniciarRequest request);

    UsuarioResponse confirmarReconfiguracionTotp(String correoAutenticado, TotpConfirmarRequest request);

    UsuarioResponse actualizarMetodo2faPreferido(String correoAutenticado, Metodo2faRequest request);
}
