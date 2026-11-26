package com.feasthook.persistencia;

import java.time.Instant;
import java.util.List;

public interface FavoritoRepository {

    void agregar(long usuarioId, long localId, Instant fecha);

    void eliminar(long usuarioId, long localId);

    boolean esFavorito(long usuarioId, long localId);

    List<Long> listarLocalesFavoritos(long usuarioId);

    List<Long> listarUsuariosConFavorito(long localId);
}
