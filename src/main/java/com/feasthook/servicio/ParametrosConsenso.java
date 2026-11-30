package com.feasthook.servicio;

import com.feasthook.config.Configuracion;

/**
 * Parámetros configurables del motor de consenso y detección de anomalías (RN-02, RN-03, RNF-05).
 */
public record ParametrosConsenso(
        double vidaMediaMin,
        double tMaxMin,
        double sMin,
        double k,
        int nMin,
        double toleranciaAforo,
        double toleranciaCola,
        double toleranciaEntrada,
        double umbralSospecha) {

    public static ParametrosConsenso desde(Configuracion config) {
        return new ParametrosConsenso(
                config.decimal("consenso.vidaMediaMin"),
                config.decimal("consenso.tMaxMin"),
                config.decimal("consenso.sMin"),
                config.decimal("consenso.k"),
                config.entero("consenso.nMin"),
                config.decimal("consenso.toleranciaAforo"),
                config.decimal("consenso.toleranciaCola"),
                config.decimal("consenso.toleranciaEntrada"),
                config.decimal("reputacion.umbralSospecha")
        );
    }
}
