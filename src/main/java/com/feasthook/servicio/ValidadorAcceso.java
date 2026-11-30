package com.feasthook.servicio;

import com.feasthook.excepcion.CuentaSuspendidaException;
import com.feasthook.excepcion.OperacionNoPermitidaException;
import com.feasthook.modelo.EstadoCuenta;
import com.feasthook.modelo.Rol;
import com.feasthook.modelo.Usuario;

/**
 * Validaciones comunes de sesión, estado de cuenta y rol para acciones de participación
 * ciudadana (emisión de reportes y emisión de votos, RN-01.6 y RN-04.3).
 */
public final class ValidadorAcceso {

    private ValidadorAcceso() {
    }

    /**
     * Comprueba que el usuario haya iniciado sesión, su cuenta esté activa
     * y su rol le permita realizar la acción solicitada.
     */
    public static void verificarPermisoParticipacion(Usuario usuario, String accion) {
        if (usuario == null) {
            throw new OperacionNoPermitidaException("Debes iniciar sesión para " + accion);
        }
        if (usuario.getEstado() == EstadoCuenta.SUSPENDIDA) {
            throw new CuentaSuspendidaException(usuario.getMotivoSuspension());
        }
        if (usuario.getRol() == Rol.PROMOTOR || !usuario.puedeReportar()) {
            throw new OperacionNoPermitidaException("Tu cuenta no tiene permiso para " + accion);
        }
    }
}
