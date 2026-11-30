package com.feasthook.servicio;

import com.feasthook.modelo.EstadoSimulacion;

import java.util.Map;

/**
 * Resultado de la evaluación de una simulación comparando estado real vs consensuado (RF-25, OE-04).
 */
public record InformeEvaluacion(
        long simulacionId,
        long semilla,
        EstadoSimulacion estadoFinal,
        int totalFranjas,
        int franjasConDatos,
        double errorMedioAforo,
        double pctFranjasCorrectas,
        int reportesHonestos,
        int reportesMaliciosos,
        Map<Long, Double> errorMedioPorLocal) {
}
