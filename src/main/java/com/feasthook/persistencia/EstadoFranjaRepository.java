package com.feasthook.persistencia;

import com.feasthook.modelo.EstadoFranja;

import java.util.List;

public interface EstadoFranjaRepository {

    EstadoFranja guardarOActualizar(EstadoFranja franja);

    List<EstadoFranja> listarPorLocal(long localId, Long simulacionId);

    List<EstadoFranja> listarPorSimulacion(long simulacionId);
}
