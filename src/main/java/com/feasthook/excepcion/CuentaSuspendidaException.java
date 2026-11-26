package com.feasthook.excepcion;

public class CuentaSuspendidaException extends ReglaNegocioException {

    public CuentaSuspendidaException(String motivo) {
        super(motivo == null || motivo.isBlank()
                ? "Tu cuenta está suspendida"
                : "Tu cuenta está suspendida: " + motivo);
    }
}
