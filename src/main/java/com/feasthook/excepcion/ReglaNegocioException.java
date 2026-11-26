package com.feasthook.excepcion;

/**
 * Excepción base para cualquier regla de negocio incumplida (RN-01 a RN-05).
 * El controlador la captura para mostrar un aviso comprensible al usuario.
 */
public abstract class ReglaNegocioException extends RuntimeException {

    protected ReglaNegocioException(String mensaje) {
        super(mensaje);
    }
}
