package com.feasthook.util;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZonedDateTime;

/**
 * Reloj controlable para ejecutar simulaciones de noche de forma determinista (RNF-06, CU-12).
 */
public class RelojSimulado extends Clock {

    private final ZoneId zona;
    private Instant instanteActual;

    public RelojSimulado(Instant inicio, ZoneId zona) {
        if (inicio == null || zona == null) {
            throw new IllegalArgumentException("El instante inicial y la zona horaria son obligatorios");
        }
        this.instanteActual = inicio;
        this.zona = zona;
    }

    @Override
    public ZoneId getZone() {
        return zona;
    }

    @Override
    public Clock withZone(ZoneId zone) {
        return new RelojSimulado(instant(), zone);
    }

    @Override
    public synchronized Instant instant() {
        return instanteActual;
    }

    public synchronized void avanzar(Duration duracion) {
        if (duracion == null || duracion.isNegative()) {
            throw new IllegalArgumentException("La duración a avanzar no puede ser negativa");
        }
        this.instanteActual = this.instanteActual.plus(duracion);
    }

    public synchronized void fijar(Instant instante) {
        if (instante == null) {
            throw new IllegalArgumentException("El instante no puede ser nulo");
        }
        this.instanteActual = instante;
    }

    public synchronized ZonedDateTime ahoraZoned() {
        return ZonedDateTime.ofInstant(instanteActual, zona);
    }
}
