package com.feasthook.persistencia;

import com.feasthook.modelo.EstadoReporte;
import com.feasthook.modelo.Reporte;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface ReporteRepository extends Repository<Reporte, Long> {

    List<Reporte> recientesDeLocal(long localId, Instant desde);

    List<Reporte> recientesDeLocalEnNoche(long localId, LocalDate nocheOperativa, Instant desde);

    Optional<Reporte> ultimoDeUsuario(long usuarioId);

    Optional<Reporte> ultimoDeUsuarioEnLocal(long usuarioId, long localId);

    /**
     * Bloquea la fila del reporte (SELECT ... FOR UPDATE) dentro de una transacción
     * para resolver su estado y actualizar reputaciones de forma atómica (CL-11).
     */
    Optional<Reporte> bloquearParaResolver(long reporteId);

    List<Reporte> listarPorUsuario(long usuarioId);

    List<Reporte> listarSospechosos();

    List<Reporte> listarPorEstadoYAntesDe(EstadoReporte estado, Instant antesDe);

    void actualizarEstado(long reporteId, EstadoReporte nuevoEstado);
}
