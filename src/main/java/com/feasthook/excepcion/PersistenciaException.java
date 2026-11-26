package com.feasthook.excepcion;

/**
 * Error técnico al acceder a la base de datos (envuelve SQLException).
 */
public class PersistenciaException extends RuntimeException {

    public PersistenciaException(String mensaje, Throwable causa) {
        super(mensaje, causa);
    }

    public PersistenciaException(String mensaje) {
        super(mensaje);
    }
}
