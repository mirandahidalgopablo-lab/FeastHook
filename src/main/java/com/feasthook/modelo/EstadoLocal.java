package com.feasthook.modelo;

import java.math.BigDecimal;

/**
 * Estado consensuado actual de un local calculado al vuelo (no se persiste en Local).
 */
public record EstadoLocal(
        Integer nivelAforo,
        Integer colaMin,
        BigDecimal precioEntrada,
        BigDecimal precioCopa,
        double fiabilidad,
        double pesoTotal,
        int nReportes) {

    public static EstadoLocal sinDatos(double pesoTotal, int nReportes) {
        return new EstadoLocal(null, null, null, null, 0.0, pesoTotal, nReportes);
    }

    public boolean suficiente() {
        return nivelAforo != null || colaMin != null || precioEntrada != null || precioCopa != null;
    }

    public boolean suficiente(double sMin) {
        return pesoTotal >= sMin && suficiente();
    }
}
