package com.feasthook.modelo;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Reputación de un usuario, acotada siempre al intervalo [0.10, 2.00] (RN-04.1).
 */
public record Reputacion(BigDecimal valor) {

    public static final BigDecimal MIN = new BigDecimal("0.10");
    public static final BigDecimal MAX = new BigDecimal("2.00");
    public static final BigDecimal INICIAL = new BigDecimal("1.00");

    public Reputacion {
        if (valor == null) {
            throw new IllegalArgumentException("La reputación no puede ser nula");
        }
        valor = valor.setScale(2, RoundingMode.HALF_UP);
        if (valor.compareTo(MIN) < 0 || valor.compareTo(MAX) > 0) {
            throw new IllegalArgumentException("La reputación debe estar entre 0.10 y 2.00: " + valor);
        }
    }

    public static Reputacion inicial() {
        return new Reputacion(INICIAL);
    }

    public static Reputacion de(double valor) {
        return new Reputacion(BigDecimal.valueOf(valor));
    }

    // RN-04.2: suma o resta el delta y recorta al intervalo [0.10, 2.00]
    public Reputacion aplicar(BigDecimal delta) {
        if (delta == null) {
            throw new IllegalArgumentException("El cambio de reputación no puede ser nulo");
        }
        BigDecimal nuevo = this.valor.add(delta).setScale(2, RoundingMode.HALF_UP);
        if (nuevo.compareTo(MIN) < 0) {
            nuevo = MIN;
        } else if (nuevo.compareTo(MAX) > 0) {
            nuevo = MAX;
        }
        return new Reputacion(nuevo);
    }

    public double comoDouble() {
        return valor.doubleValue();
    }
}
