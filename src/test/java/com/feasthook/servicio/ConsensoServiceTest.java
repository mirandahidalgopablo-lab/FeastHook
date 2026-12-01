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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ConsensoServiceTest {

    private ConsensoService consenso;
    private Instant ahora;

    @BeforeEach
    void preparar() {
        ParametrosConsenso params = new ParametrosConsenso(
                20.0, 90.0, 1.5, 3.0, 5, 1.0, 10.0, 3.0, 0.5
        );
        consenso = new ConsensoService(params);
        ahora = Instant.parse("2026-11-28T01:00:00Z");
    }

    @Test
    void tablaDePesosDeRn02() {
        assertEquals(1.00, consenso.peso(0), 0.001);
        assertEquals(0.71, consenso.peso(10), 0.01);
        assertEquals(0.50, consenso.peso(20), 0.001);
        assertEquals(0.21, consenso.peso(45), 0.01);
        assertEquals(0.044, consenso.peso(90), 0.005);
        assertEquals(0.0, consenso.peso(91), 0.0001);
    }

    @Test
    void fiabilidadSegunPesoTotal() {
        assertEquals(0.0, consenso.fiabilidad(0.0), 0.0001);
        assertEquals(0.96, consenso.fiabilidad(9.7), 0.01);
    }

    @Test
    void sinDatosSuficientesConUnUnicoReporte() {
        Reporte unico = reporte(1L, 0, 4, 15, "10.00");
        EstadoLocal estado = consenso.calcular(List.of(unico), ahora);
        assertFalse(estado.suficiente());
        assertEquals(1.0, estado.pesoTotal(), 0.001);
    }

    @Test
    void calculaEstadoRedondeadoConReportesSuficientes() {
        Reporte r1 = reporte(1L, 0, 4, 12, "10.20");
        Reporte r2 = reporte(2L, 0, 4, 18, "10.40");
        EstadoLocal estado = consenso.calcular(List.of(r1, r2), ahora);
        assertTrue(estado.suficiente());
        assertEquals(4, estado.nivelAforo());
        assertEquals(15, estado.colaMin());
        assertEquals(new BigDecimal("10.50"), estado.precioEntrada());
    }

    @Test
    void madCeroAplicaToleranciaMinimaDelta() {
        List<Reporte> previos = List.of(
                reporte(1L, 5, 3, 10, "10.00"),
                reporte(2L, 6, 3, 10, "10.00"),
                reporte(3L, 7, 3, 10, "10.00"),
                reporte(4L, 8, 3, 10, "10.00"),
                reporte(5L, 9, 3, 10, "10.00")
        );
        assertEquals(0.0, consenso.mad(List.of(3.0, 3.0, 3.0, 3.0, 3.0), 3.0), 0.0001);

        Reporte dentroDeTolerancia = reporte(6L, 0, 4, 10, "10.00");
        assertFalse(consenso.esAnomalo(dentroDeTolerancia, previos, Reputacion.inicial(), ahora));

        Reporte fueraDeTolerancia = reporte(7L, 0, 5, 10, "10.00");
        assertTrue(consenso.esAnomalo(fueraDeTolerancia, previos, Reputacion.inicial(), ahora));
    }

    @Test
    void cumpleRnf04QuinientosReportesEnMenosDe200Ms() {
        List<Reporte> reportes = new java.util.ArrayList<>(500);
        for (int i = 0; i < 500; i++) {
            reportes.add(reporte((i % 40) + 1L, i % 60, (i % 5) + 1, (i % 6) * 5, "12.00"));
        }
        long inicio = System.nanoTime();
        EstadoLocal estado = consenso.calcular(reportes, ahora);
        long duracionMs = (System.nanoTime() - inicio) / 1_000_000L;

        assertTrue(estado.suficiente());
        assertEquals(500, estado.nReportes());
        assertTrue(duracionMs < 200, "RNF-04 exige < 200 ms para 500 reportes, tardó " + duracionMs + " ms");
    }

    private Reporte reporte(long usuarioId, int edadMin, int aforo, int cola, String entrada) {
        return new Reporte(
                null,
                usuarioId,
                1L,
                ahora.minus(edadMin, ChronoUnit.MINUTES),
                LocalDate.of(2026, 11, 27),
                aforo,
                cola,
                new BigDecimal(entrada),
                null,
                25.0,
                EstadoReporte.VALIDO,
                null,
                null
        );
    }
}
