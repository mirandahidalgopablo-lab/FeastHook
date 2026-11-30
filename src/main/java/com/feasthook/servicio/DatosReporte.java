package com.feasthook.servicio;

import java.math.BigDecimal;

/**
 * Valores observados por el usuario al emitir un reporte (RF-14).
 */
public record DatosReporte(
        Integer nivelAforo,
        Integer colaMin,
        BigDecimal precioEntrada,
        BigDecimal precioCopa) {

    public boolean tieneAlgunDato() {
        return nivelAforo != null || colaMin != null || precioEntrada != null || precioCopa != null;
    }
}
