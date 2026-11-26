package com.feasthook.persistencia;

import com.feasthook.modelo.Alerta;
import com.feasthook.modelo.TipoAlerta;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface AlertaRepository {

    Optional<Alerta> buscarActiva(long localId, TipoAlerta tipo);

    Optional<Alerta> buscarPorId(long alertaId);

    Alerta guardar(Alerta alerta);

    void cerrar(long alertaId, Instant fin);

    List<Alerta> listarActivasPorLocal(long localId);
}
