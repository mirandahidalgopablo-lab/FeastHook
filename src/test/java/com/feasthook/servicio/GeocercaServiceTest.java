package com.feasthook.servicio;

import com.feasthook.config.Configuracion;
import com.feasthook.excepcion.DatoInvalidoException;
import com.feasthook.excepcion.DesplazamientoImposibleException;
import com.feasthook.excepcion.FueraDeGeocercaException;
import com.feasthook.excepcion.PrecisionInsuficienteException;
import com.feasthook.modelo.Coordenada;
import com.feasthook.modelo.Local;
import com.feasthook.modelo.TipoLocal;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GeocercaServiceTest {

    private GeocercaService geocerca;
    private Local salaHercules;
    private Local nervionSur;

    @BeforeEach
    void preparar() {
        geocerca = new GeocercaService(new Configuracion());
        salaHercules = new Local(1L, "Sala Hércules", TipoLocal.DISCOTECA,
                new Coordenada(37.3992, -5.9936), "Alameda de Hércules, 42", 450, true, 2L);
        nervionSur = new Local(5L, "Discoteca Nervión Sur", TipoLocal.DISCOTECA,
                new Coordenada(37.3824, -5.9738), "Av. Eduardo Dato, 69", 700, true, 2L);
    }

    @Test
    void aceptaUbicacionDentroDeGeocercaYEnLimiteDePrecision() {
        double distancia = geocerca.validarPresencia(salaHercules.getUbicacion(), 50.0, salaHercules);
        assertEquals(0.0, distancia, 0.001);

        // ~111 m al norte (dentro de 150 m)
        Coordenada cerca = new Coordenada(37.4002, -5.9936);
        double dCerca = geocerca.validarPresencia(cerca, 15.0, salaHercules);
        assertTrue(dCerca > 100.0 && dCerca <= 150.0);
    }

    @Test
    void rechazaPosicionNulaPrecisionInvalidaYFueraDeGeocerca() {
        Coordenada lejos = new Coordenada(37.4020, -5.9936); // > 300 m

        FueraDeGeocercaException ex = assertThrows(FueraDeGeocercaException.class,
                () -> geocerca.validarPresencia(lejos, 10.0, salaHercules));

        assertAll(
                () -> assertTrue(ex.getDistanciaMetros() > 150.0),
                () -> assertEquals(150.0, ex.getRadioMaximo(), 0.001),
                () -> assertThrows(DatoInvalidoException.class,
                        () -> geocerca.validarPresencia(null, 10.0, salaHercules)),
                () -> assertThrows(PrecisionInsuficienteException.class,
                        () -> geocerca.validarPresencia(salaHercules.getUbicacion(), -0.1, salaHercules)),
                () -> assertThrows(PrecisionInsuficienteException.class,
                        () -> geocerca.validarPresencia(salaHercules.getUbicacion(), 50.1, salaHercules))
        );
    }

    @Test
    void validaDesplazamientoEntreLocalesYEvitaDivisionPorCero() {
        Instant base = Instant.parse("2026-11-28T00:00:00Z");

        assertAll(
                // Mismo local o anterior nulo -> permitido
                () -> assertDoesNotThrow(() -> geocerca.validarDesplazamiento(salaHercules, null, base, base)),
                () -> assertDoesNotThrow(() -> geocerca.validarDesplazamiento(salaHercules, salaHercules, base, base)),
                // ~2.55 km en 10 minutos (~15.3 km/h <= 30 km/h) -> permitido
                () -> assertDoesNotThrow(() -> geocerca.validarDesplazamiento(nervionSur, salaHercules, base, base.plusSeconds(600))),
                // ~2.55 km en 60 segundos (~153 km/h > 30 km/h) -> rechazado
                () -> assertThrows(DesplazamientoImposibleException.class,
                        () -> geocerca.validarDesplazamiento(nervionSur, salaHercules, base, base.plusSeconds(60))),
                // Mismo instante en locales distintos -> rechazado sin división por cero
                () -> assertThrows(DesplazamientoImposibleException.class,
                        () -> geocerca.validarDesplazamiento(nervionSur, salaHercules, base, base))
        );
    }
}
