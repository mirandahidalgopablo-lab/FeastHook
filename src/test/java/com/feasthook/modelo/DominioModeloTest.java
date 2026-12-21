package com.feasthook.modelo;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DominioModeloTest {

    @Test
    void coordenadaCalculaDistanciaYValidaRangos() {
        Coordenada alameda = new Coordenada(37.3992, -5.9936);
        Coordenada nervion = new Coordenada(37.3824, -5.9738);

        assertAll(
                () -> assertEquals(0.0, alameda.distanciaMetros(alameda), 0.0001),
                () -> assertTrue(alameda.distanciaMetros(nervion) > 2400.0 && alameda.distanciaMetros(nervion) < 2700.0),
                () -> assertThrows(IllegalArgumentException.class, () -> alameda.distanciaMetros(null)),
                () -> assertThrows(IllegalArgumentException.class, () -> new Coordenada(Double.NaN, -5.99)),
                () -> assertThrows(IllegalArgumentException.class, () -> new Coordenada(90.0001, -5.99)),
                () -> assertThrows(IllegalArgumentException.class, () -> new Coordenada(-90.0001, -5.99)),
                () -> assertThrows(IllegalArgumentException.class, () -> new Coordenada(37.39, Double.NaN)),
                () -> assertThrows(IllegalArgumentException.class, () -> new Coordenada(37.39, 180.0001)),
                () -> assertThrows(IllegalArgumentException.class, () -> new Coordenada(37.39, -180.0001))
        );
    }

    @Test
    void reputacionRespetaLimitesYRecortaCambiosAsimetricos() {
        Reputacion cercaMax = Reputacion.de(1.98);
        Reputacion cercaMin = Reputacion.de(0.20);

        assertAll(
                () -> assertEquals(new BigDecimal("1.00"), Reputacion.inicial().valor()),
                () -> assertEquals(new BigDecimal("2.00"), cercaMax.aplicar(new BigDecimal("0.05")).valor()),
                () -> assertEquals(new BigDecimal("0.10"), cercaMin.aplicar(new BigDecimal("-0.15")).valor()),
                () -> assertThrows(IllegalArgumentException.class, () -> new Reputacion(null)),
                () -> assertThrows(IllegalArgumentException.class, () -> Reputacion.de(0.09)),
                () -> assertThrows(IllegalArgumentException.class, () -> Reputacion.de(2.01)),
                () -> assertThrows(IllegalArgumentException.class, () -> Reputacion.inicial().aplicar(null))
        );
    }

    @Test
    void horarioManejaCruceMedianocheEIntervaloSemiabierto() {
        Horario nocturno = new Horario(1L, 1L, DayOfWeek.FRIDAY, LocalTime.of(23, 30), LocalTime.of(6, 0));
        Horario diurno = new Horario(2L, 1L, DayOfWeek.SATURDAY, LocalTime.of(16, 0), LocalTime.of(22, 0));

        assertAll(
                () -> assertTrue(nocturno.cruzaMedianoche()),
                () -> assertFalse(nocturno.contiene(null)),
                () -> assertFalse(nocturno.contiene(LocalTime.of(23, 29))),
                () -> assertTrue(nocturno.contiene(LocalTime.of(23, 30))),
                () -> assertTrue(nocturno.contiene(LocalTime.of(2, 0))),
                () -> assertTrue(nocturno.contiene(LocalTime.of(5, 59))),
                () -> assertFalse(nocturno.contiene(LocalTime.of(6, 0))),
                () -> assertFalse(diurno.cruzaMedianoche()),
                () -> assertTrue(diurno.contiene(LocalTime.of(16, 0))),
                () -> assertFalse(diurno.contiene(LocalTime.of(22, 0)))
        );
    }

    @Test
    void tramoPrecioDetectaSolapesYPertenenciaEnNocheOperativa() {
        TramoPrecio primero = new TramoPrecio(1L, 1L, DayOfWeek.FRIDAY,
                LocalTime.of(23, 30), LocalTime.of(1, 30), new BigDecimal("10.00"), 1);
        TramoPrecio consecutivo = new TramoPrecio(2L, 1L, DayOfWeek.FRIDAY,
                LocalTime.of(1, 30), LocalTime.of(6, 0), new BigDecimal("15.00"), 1);
        TramoPrecio solapado = new TramoPrecio(3L, 1L, DayOfWeek.FRIDAY,
                LocalTime.of(1, 0), LocalTime.of(3, 0), new BigDecimal("12.00"), 1);
        TramoPrecio otroDia = new TramoPrecio(4L, 1L, DayOfWeek.SATURDAY,
                LocalTime.of(0, 0), LocalTime.of(3, 0), new BigDecimal("12.00"), 1);

        assertAll(
                () -> assertFalse(primero.seSolapaCon(consecutivo)),
                () -> assertTrue(primero.seSolapaCon(solapado)),
                () -> assertFalse(primero.seSolapaCon(otroDia)),
                () -> assertFalse(primero.seSolapaCon(null)),
                () -> assertTrue(primero.contiene(LocalTime.of(23, 30))),
                () -> assertTrue(primero.contiene(LocalTime.of(0, 45))),
                () -> assertFalse(primero.contiene(LocalTime.of(1, 30))),
                () -> assertFalse(primero.contiene(null))
        );
    }

    @Test
    void nivelAforoYEstadosDeReporteYUsuarioSonCoherentes() {
        Reporte valido = new Reporte(1L, 1L, 1L, Instant.now(), LocalDate.now(), 3, 10, null, null, 10.0, EstadoReporte.VALIDO, null, null);
        Reporte consensuado = new Reporte(2L, 1L, 1L, Instant.now(), LocalDate.now(), 3, 10, null, null, 10.0, EstadoReporte.CONSENSUADO, null, null);
        Reporte sospechoso = new Reporte(3L, 1L, 1L, Instant.now(), LocalDate.now(), 3, 10, null, null, 10.0, EstadoReporte.SOSPECHOSO, null, null);
        Reporte descartado = new Reporte(4L, 1L, 1L, Instant.now(), LocalDate.now(), 3, 10, null, null, 10.0, EstadoReporte.DESCARTADO, null, null);

        Usuario normal = new Usuario(1L, "ana", "a@b.es", "h", Rol.USUARIO, Reputacion.inicial(), EstadoCuenta.ACTIVA, null, false, null, Instant.now());
        Usuario promotor = new Usuario(2L, "pro", "p@b.es", "h", Rol.PROMOTOR, Reputacion.inicial(), EstadoCuenta.ACTIVA, null, false, null, Instant.now());
        Usuario suspendido = new Usuario(3L, "sus", "s@b.es", "h", Rol.USUARIO, Reputacion.inicial(), EstadoCuenta.SUSPENDIDA, "spam", false, null, Instant.now());

        assertAll(
                () -> assertEquals("4/5 Lleno", NivelAforo.desdeNivel(4).textoMarcador()),
                () -> assertEquals("5/5 · A tope", NivelAforo.desdeNivel(5).textoFicha()),
                () -> assertThrows(IllegalArgumentException.class, () -> NivelAforo.desdeNivel(0)),
                () -> assertThrows(IllegalArgumentException.class, () -> NivelAforo.desdeNivel(6)),
                () -> assertTrue(valido.cuentaParaConsenso()),
                () -> assertTrue(consensuado.cuentaParaConsenso()),
                () -> assertFalse(sospechoso.cuentaParaConsenso()),
                () -> assertFalse(descartado.cuentaParaConsenso()),
                () -> assertTrue(normal.puedeReportar()),
                () -> assertFalse(promotor.puedeReportar()),
                () -> assertFalse(suspendido.puedeReportar())
        );
    }
}
