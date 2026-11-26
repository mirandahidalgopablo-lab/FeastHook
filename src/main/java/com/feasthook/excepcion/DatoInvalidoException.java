package com.feasthook.excepcion;

public class DatoInvalidoException extends ReglaNegocioException {

    public DatoInvalidoException(String mensaje) {
        super(mensaje);
    }
}
