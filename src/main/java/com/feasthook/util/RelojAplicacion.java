package com.feasthook.util;

import java.time.Clock;
import java.time.DayOfWeek;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.temporal.TemporalAdjusters;

/**
 * Reloj de la aplicación que funciona con la hora real del sistema o, cuando se activa
 * el modo prueba, simula un viernes a las 23:50 avanzando segundo a segundo para permitir
 * probar reportes, consenso, precios y votos cualquier día a cualquier hora.
 */
public class RelojAplicacion extends Clock {

    private final ZoneId zona;
    private volatile boolean modoPrueba;
    private volatile Instant baseSimulada;
    private volatile Instant referenciaReal;

    public RelojAplicacion(ZoneId zona) {
        this.zona = zona;
    }

    public synchronized void activarModoPrueba(boolean activo) {
        this.modoPrueba = activo;
        if (activo) {
            ZonedDateTime viernesNoche = ZonedDateTime.now(zona)
                    .with(TemporalAdjusters.previousOrSame(DayOfWeek.FRIDAY))
                    .withHour(23)
                    .withMinute(50)
                    .withSecond(0)
                    .withNano(0);
            this.baseSimulada = viernesNoche.toInstant();
            this.referenciaReal = Instant.now();
        }
    }

    public boolean isModoPrueba() {
        return modoPrueba;
    }

    @Override
    public ZoneId getZone() {
        return zona;
    }

    @Override
    public Clock withZone(ZoneId zone) {
        RelojAplicacion copia = new RelojAplicacion(zone);
        if (this.modoPrueba) {
            copia.activarModoPrueba(true);
        }
        return copia;
    }

    @Override
    public Instant instant() {
        if (!modoPrueba) {
            return Instant.now();
        }
        Duration transcurrido = Duration.between(referenciaReal, Instant.now());
        return baseSimulada.plus(transcurrido.isNegative() ? Duration.ZERO : transcurrido);
    }
}
