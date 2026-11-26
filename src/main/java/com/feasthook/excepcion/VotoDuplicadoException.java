package com.feasthook.excepcion;

public class VotoDuplicadoException extends ReglaNegocioException {

    public VotoDuplicadoException() {
        super("Ya has votado este reporte");
    }
}
