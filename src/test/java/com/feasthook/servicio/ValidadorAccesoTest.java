package com.feasthook.servicio;

import com.feasthook.excepcion.CuentaSuspendidaException;
import com.feasthook.excepcion.OperacionNoPermitidaException;
import com.feasthook.modelo.EstadoCuenta;
import com.feasthook.modelo.Reputacion;
import com.feasthook.modelo.Rol;
import com.feasthook.modelo.Usuario;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ValidadorAccesoTest {

    @Test
    void permiteSoloUsuariosActivosNoPromotores() {
        Usuario ciudadano = usuario(Rol.USUARIO, EstadoCuenta.ACTIVA, null);
        Usuario admin = usuario(Rol.ADMIN, EstadoCuenta.ACTIVA, null);
        Usuario promotor = usuario(Rol.PROMOTOR, EstadoCuenta.ACTIVA, null);
        Usuario enRevision = usuario(Rol.USUARIO, EstadoCuenta.EN_REVISION, null);
        Usuario suspendido = usuario(Rol.USUARIO, EstadoCuenta.SUSPENDIDA, "Reportes falsos reiterados");

        CuentaSuspendidaException exSusp = assertThrows(CuentaSuspendidaException.class,
                () -> ValidadorAcceso.verificarPermisoParticipacion(suspendido, "emitir reportes"));

        assertAll(
                () -> assertDoesNotThrow(() -> ValidadorAcceso.verificarPermisoParticipacion(ciudadano, "emitir reportes")),
                () -> assertDoesNotThrow(() -> ValidadorAcceso.verificarPermisoParticipacion(admin, "votar reportes")),
                () -> assertThrows(OperacionNoPermitidaException.class,
                        () -> ValidadorAcceso.verificarPermisoParticipacion(null, "emitir reportes")),
                () -> assertThrows(OperacionNoPermitidaException.class,
                        () -> ValidadorAcceso.verificarPermisoParticipacion(promotor, "emitir reportes")),
                () -> assertThrows(OperacionNoPermitidaException.class,
                        () -> ValidadorAcceso.verificarPermisoParticipacion(enRevision, "votar reportes")),
                () -> assertTrue(exSusp.getMessage().contains("Reportes falsos reiterados"))
        );
    }

    private Usuario usuario(Rol rol, EstadoCuenta estado, String motivo) {
        return new Usuario(1L, "user", "u@feasthook.es", "hash", rol,
                Reputacion.inicial(), estado, motivo, false, null, Instant.now());
    }
}
