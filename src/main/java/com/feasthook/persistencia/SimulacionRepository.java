package com.feasthook.persistencia;

import com.feasthook.modelo.EstadoSimulacion;
import com.feasthook.modelo.Simulacion;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public interface SimulacionRepository extends Repository<Simulacion, Long> {

    void actualizarResultado(long simulacionId, Instant fin, EstadoSimulacion estado,
                             BigDecimal errorMedioAforo, BigDecimal pctFranjasCorrectas);

    List<Simulacion> listarTodas();
}
