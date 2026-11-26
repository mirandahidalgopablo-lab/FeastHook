package com.feasthook.persistencia;

import com.feasthook.modelo.CambioReputacion;

import java.util.List;

public interface CambioReputacionRepository {

    CambioReputacion guardar(CambioReputacion cambio);

    List<CambioReputacion> listarPorUsuario(long usuarioId);
}
