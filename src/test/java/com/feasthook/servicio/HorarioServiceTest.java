package com.feasthook.servicio;

import com.feasthook.config.Configuracion;
import com.feasthook.modelo.Coordenada;
import com.feasthook.modelo.Horario;
import com.feasthook.modelo.Local;
import com.feasthook.modelo.TipoLocal;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HorarioServiceTest {

    private static final ZoneId MADRID = ZoneId.of("Europe/Madrid");
    private HorarioService horarioService;
    private Local local;

    @BeforeEach
    void preparar() {
        horarioService = new HorarioService(null, new Configuracion(), MADRID);
        local = new Local(1L, "Sala Hércules", TipoLocal.DISCOTECA,
                new Coordenada(37.3992, -5.9936), "Alameda, 42", 450, true, 2L);
    }

    @Test
    void calculaNocheOperativaEnFronteraDeLasOcho() {
        assertAll(
                () -> assertEquals(LocalDate.of(2026, 11, 27),
                        horarioService.nocheOperativa(LocalDateTime.of(2026, 11, 28, 7, 59))),
                () -> assertEquals(LocalDate.of(2026, 11, 28),
                        horarioService.nocheOperativa(LocalDateTime.of(2026, 11, 28, 8, 0))),
                () -> assertEquals(LocalDate.of(2026, 11, 27),
                        horarioService.nocheOperativa(LocalDateTime.of(2026, 11, 27, 23, 50)))
        );
    }

    @Test
    void determinaSiLocalEstaAbiertoConListaYModoPrueba() {
        Horario viernes = new Horario(1L, 1L, DayOfWeek.FRIDAY, LocalTime.of(23, 30), LocalTime.of(6, 0));
        ZonedDateTime madrugadaSabado = ZonedDateTime.of(2026, 11, 28, 2, 0, 0, 0, MADRID);
        ZonedDateTime lunesTarde = ZonedDateTime.of(2026, 11, 30, 19, 0, 0, 0, MADRID);
        Local inactivo = new Local(2L, "Cerrada", TipoLocal.PUB,
                new Coordenada(37.39, -5.99), "Calle X", 100, false, null);

        assertAll(
                () -> assertTrue(horarioService.estaAbierto(local, List.of(viernes), madrugadaSabado)),
                () -> assertFalse(horarioService.estaAbierto(local, List.of(viernes), lunesTarde)),
                () -> assertFalse(horarioService.estaAbierto(inactivo, List.of(viernes), madrugadaSabado)),
                () -> assertFalse(horarioService.estaAbierto(null, List.of(viernes), madrugadaSabado)),
                () -> assertFalse(horarioService.estaAbierto(local, null, madrugadaSabado))
        );

        horarioService.setModoPrueba(() -> true);
        assertTrue(horarioService.estaAbierto(local, List.of(), lunesTarde));
        assertFalse(horarioService.estaAbierto(inactivo, List.of(viernes), madrugadaSabado));
    }
}
