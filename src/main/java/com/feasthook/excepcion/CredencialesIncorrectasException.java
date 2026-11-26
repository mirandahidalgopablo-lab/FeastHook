package com.feasthook.excepcion;

public class CredencialesIncorrectasException extends ReglaNegocioException {

    public CredencialesIncorrectasException(String mensaje) {
        super(mensaje);
    }
}
