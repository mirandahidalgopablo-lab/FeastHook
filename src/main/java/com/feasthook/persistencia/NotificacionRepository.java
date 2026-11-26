package com.feasthook.persistencia;

import com.feasthook.modelo.Notificacion;

import java.util.List;

public interface NotificacionRepository {

    Notificacion guardar(Notificacion notificacion);

    List<Notificacion> listarPorUsuario(long usuarioId);

    int contarNoLeidas(long usuarioId);

    void marcarLeida(long notificacionId);
}
