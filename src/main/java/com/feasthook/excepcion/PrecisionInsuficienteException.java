package com.feasthook.excepcion;

public class PrecisionInsuficienteException extends ReglaNegocioException {

    public PrecisionInsuficienteException(double precisionActual, double precisionMaxima) {
        super(String.format("La precisión de tu ubicación (%.0f m) supera el máximo permitido (%.0f m)",
                precisionActual, precisionMaxima));
    }
}
