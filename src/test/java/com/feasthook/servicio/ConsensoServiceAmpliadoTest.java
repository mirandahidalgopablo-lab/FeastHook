package com.feasthook.servicio;

import com.feasthook.modelo.EstadoLocal;
import com.feasthook.modelo.EstadoReporte;
import com.feasthook.modelo.Reporte;
import com.feasthook.modelo.Reputacion;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ConsensoServiceAmpliadoTest {

    private ConsensoService consenso;
    private Instant ahora;

    @BeforeEach
    void preparar() {
        consenso = new ConsensoService(new ParametrosConsenso(
                20.0, 90.0, 1.5, 3.0, 5, 1.0, 10.0, 3.0, 0.5
        ));
        ahora = Instant.parse("2026-11-28T01:00:00Z");
    }

    @Test
    void validaEntradasYEmpateExactoEnMedianaPonderada() {
        assertAll(
                () -> assertEquals(1.0, consenso.peso(-5.0), 0.0001),
                () -> assertEquals(0.0, consenso.fiabilidad(-1.0), 0.0001),
                () -> assertEquals(10.0, consenso.medianaPonderada(List.of(10.0), List.of(2.0)), 0.0001),
                () -> assertEquals(15.0, consenso.medianaPonderada(List.of(10.0, 20.0), List.of(1.0, 1.0)), 0.0001),
                () -> assertEquals(20.0, consenso.medianaPonderada(List.of(5.0, 20.0), List.of(0.0, 2.0)), 0.0001),
                () -> assertThrows(IllegalArgumentException.class, () -> consenso.medianaPonderada(null, List.of(1.0))),
                () -> assertThrows(IllegalArgumentException.class, () -> consenso.medianaPonderada(List.of(), List.of())),
                () -> assertThrows(IllegalArgumentException.class, () -> consenso.medianaPonderada(List.of(1.0, 2.0), List.of(1.0))),
                () -> assertThrows(IllegalArgumentException.class, () -> consenso.medianaPonderada(List.of(1.0, 2.0), List.of(0.0, -1.0)))
        );
    }

    @Test
    void calculaMadConUnoParEImpar() {
        assertAll(
                () -> assertEquals(0.0, consenso.mad(null, 0.0), 0.0001),
                () -> assertEquals(0.0, consenso.mad(List.of(5.0), 5.0), 0.0001),
                () -> assertEquals(1.0, consenso.mad(List.of(1.0, 2.0, 3.0), 2.0), 0.0001),
                () -> assertEquals(1.5, consenso.mad(List.of(1.0, 2.0, 4.0, 5.0), 3.0), 0.0001)
        );
    }

    @Test
    void excluyeSospechososDescartadosYCaducadosYPonderaPorReputacion() {
        Reporte r1 = reporte(1L, 0, 2, 0, "10.00", "6.00", EstadoReporte.VALIDO);
        Reporte r2 = reporte(2L, 0, 4, 20, "14.00", "8.00", EstadoReporte.CONSENSUADO);
        Reporte sospechoso = reporte(3L, 0, 5, 60, "50.00", "25.00", EstadoReporte.SOSPECHOSO);
        Reporte descartado = reporte(4L, 0, 5, 60, "50.00", "25.00", EstadoReporte.DESCARTADO);
        Reporte caducado = reporte(5L, 95, 5, 60, "50.00", "25.00", EstadoReporte.VALIDO);

        // Usuario 2 tiene reputación doble (2.0) -> domina sobre usuario 1 (0.5)
        Map<Long, Reputacion> reps = Map.of(1L, Reputacion.de(0.50), 2L, Reputacion.de(2.00));
        EstadoLocal estado = consenso.calcular(List.of(r1, r2, sospechoso, descartado, caducado), reps, ahora);
        EstadoLocal vacio = consenso.calcular(List.of(), ahora);

        assertAll(
                () -> assertFalse(vacio.suficiente()),
                () -> assertTrue(estado.suficiente()),
                () -> assertEquals(2, estado.nReportes()),
                () -> assertEquals(2.5, estado.pesoTotal(), 0.001),
                () -> assertEquals(4, estado.nivelAforo()),
                () -> assertEquals(20, estado.colaMin()),
                () -> assertEquals(new BigDecimal("14.00"), estado.precioEntrada()),
                () -> assertEquals(new BigDecimal("8.00"), estado.precioCopa())
        );
    }

    @Test
    void detectaAnomaliasPorReputacionBajaYPorColaOPrecioExtremos() {
        Reporte normal = reporte(10L, 0, 3, 10, "10.00", "7.00", EstadoReporte.VALIDO);
        List<Reporte> pocos = List.of(reporte(1L, 2, 3, 10, "10.00", "7.00", EstadoReporte.VALIDO));

        List<Reporte> cinco = List.of(
                reporte(1L, 2, 3, 10, "10.00", "7.00", EstadoReporte.VALIDO),
                reporte(2L, 3, 3, 10, "10.00", "7.00", EstadoReporte.VALIDO),
                reporte(3L, 4, 3, 10, "10.00", "7.00", EstadoReporte.VALIDO),
                reporte(4L, 5, 3, 10, "10.00", "7.00", EstadoReporte.VALIDO),
                reporte(5L, 6, 3, 10, "10.00", "7.00", EstadoReporte.VALIDO)
        );
        Reporte colaExtrema = reporte(6L, 0, 3, 45, "10.00", "7.00", EstadoReporte.VALIDO);
        Reporte precioExtremo = reporte(7L, 0, 3, 10, "20.00", "7.00", EstadoReporte.VALIDO);

        assertAll(
                () -> assertTrue(consenso.esAnomalo(normal, pocos, Reputacion.de(0.49), ahora)),
                () -> assertFalse(consenso.esAnomalo(normal, pocos, Reputacion.de(0.50), ahora)),
                () -> assertTrue(consenso.esAnomalo(colaExtrema, cinco, Reputacion.inicial(), ahora)),
                () -> assertTrue(consenso.esAnomalo(precioExtremo, cinco, Reputacion.inicial(), ahora)),
                () -> assertFalse(consenso.esAnomalo(normal, cinco, Reputacion.inicial(), ahora))
        );
    }

    @Test
    void evaluaToleranciaEntreDosReportes() {
        Reporte base = reporte(1L, 0, 3, 15, "12.00", "8.00", EstadoReporte.VALIDO);
        Reporte cercano = reporte(2L, 0, 4, 25, "15.00", "11.00", EstadoReporte.VALIDO);
        Reporte lejosAforo = reporte(3L, 0, 5, 15, "12.00", "8.00", EstadoReporte.VALIDO);
        Reporte lejosCola = reporte(4L, 0, 3, 26, "12.00", "8.00", EstadoReporte.VALIDO);
        Reporte lejosEntrada = reporte(5L, 0, 3, 15, "15.01", "8.00", EstadoReporte.VALIDO);
        Reporte lejosCopa = reporte(6L, 0, 3, 15, "12.00", "11.01", EstadoReporte.VALIDO);
        Reporte sinAforo = new Reporte(null, 7L, 1L, ahora, LocalDate.of(2026, 11, 27), null, 15, null, null, 10.0, EstadoReporte.VALIDO, null, null);
        Reporte sinCola = new Reporte(null, 8L, 1L, ahora, LocalDate.of(2026, 11, 27), 3, null, null, null, 10.0, EstadoReporte.VALIDO, null, null);

        assertAll(
                () -> assertFalse(consenso.dentroDeTolerancia(null, base)),
                () -> assertFalse(consenso.dentroDeTolerancia(sinAforo, sinCola)),
                () -> assertTrue(consenso.dentroDeTolerancia(base, cercano)),
                () -> assertFalse(consenso.dentroDeTolerancia(base, lejosAforo)),
                () -> assertFalse(consenso.dentroDeTolerancia(base, lejosCola)),
                () -> assertFalse(consenso.dentroDeTolerancia(base, lejosEntrada)),
                () -> assertFalse(consenso.dentroDeTolerancia(base, lejosCopa))
        );
    }

    private Reporte reporte(long usuarioId, int edadMin, int aforo, int cola,
                            String entrada, String copa, EstadoReporte estado) {
        return new Reporte(
                null, usuarioId, 1L,
                ahora.minus(edadMin, ChronoUnit.MINUTES),
                LocalDate.of(2026, 11, 27),
                aforo, cola,
                entrada != null ? new BigDecimal(entrada) : null,
                copa != null ? new BigDecimal(copa) : null,
                20.0, estado, null, null
        );
    }
}
