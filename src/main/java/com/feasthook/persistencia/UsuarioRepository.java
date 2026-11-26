package com.feasthook.persistencia;

import com.feasthook.modelo.EstadoCuenta;
import com.feasthook.modelo.Reputacion;
import com.feasthook.modelo.Usuario;

import java.util.List;
import java.util.Optional;

public interface UsuarioRepository extends Repository<Usuario, Long> {

    Optional<Usuario> buscarPorEmail(String email);

    Optional<Usuario> buscarPorAlias(String alias);

    List<Usuario> listarTodos();

    List<Usuario> listarPorEstado(EstadoCuenta estado);

    void actualizarReputacion(long usuarioId, Reputacion nuevaReputacion);

    void actualizarEstado(long usuarioId, EstadoCuenta estado, String motivoSuspension);
}
