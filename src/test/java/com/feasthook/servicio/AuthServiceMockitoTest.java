package com.feasthook.servicio;

import com.feasthook.app.SesionActual;
import com.feasthook.excepcion.CredencialesIncorrectasException;
import com.feasthook.excepcion.CuentaSuspendidaException;
import com.feasthook.excepcion.DatoInvalidoException;
import com.feasthook.modelo.EstadoCuenta;
import com.feasthook.modelo.Reputacion;
import com.feasthook.modelo.Rol;
import com.feasthook.modelo.Usuario;
import com.feasthook.persistencia.UsuarioRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mindrot.jbcrypt.BCrypt;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthServiceMockitoTest {

    @Mock private UsuarioRepository usuarioRepository;
    @Mock private SesionActual sesionActual;

    private RelojMutable reloj;
    private AuthService authService;

    @BeforeEach
    void preparar() {
        reloj = new RelojMutable(Instant.parse("2026-11-28T00:00:00Z"));
        authService = new AuthService(usuarioRepository, sesionActual, reloj);
    }

    @Test
    void registraUsuarioConHashBcryptYRechazaDuplicadosOInvalidos() {
        when(usuarioRepository.buscarPorEmail("nuevo@feasthook.es")).thenReturn(Optional.empty());
        when(usuarioRepository.buscarPorAlias("nuevo")).thenReturn(Optional.empty());
        when(usuarioRepository.guardar(any(Usuario.class))).thenAnswer(inv -> {
            Usuario u = inv.getArgument(0);
            u.setId(42L);
            return u;
        });

        Usuario creado = authService.registrar("  nuevo ", "  NUEVO@FeastHook.es ", "Segura1234");
        ArgumentCaptor<Usuario> captor = ArgumentCaptor.forClass(Usuario.class);
        verify(usuarioRepository).guardar(captor.capture());
        String hash = captor.getValue().getPasswordHash();

        when(usuarioRepository.buscarPorEmail("dup@feasthook.es")).thenReturn(Optional.of(creado));

        assertAll(
                () -> assertEquals("nuevo", creado.getAlias()),
                () -> assertEquals("nuevo@feasthook.es", creado.getEmail()),
                () -> assertNotEquals("Segura1234", hash),
                () -> assertTrue(BCrypt.checkpw("Segura1234", hash)),
                () -> assertThrows(DatoInvalidoException.class, () -> authService.registrar("ab", "a@b.es", "12345678")),
                () -> assertThrows(DatoInvalidoException.class, () -> authService.registrar("abc", "sin-arroba", "12345678")),
                () -> assertThrows(DatoInvalidoException.class, () -> authService.registrar("abc", "a@b.es", "corta")),
                () -> assertThrows(DatoInvalidoException.class, () -> authService.registrar("otro", "dup@feasthook.es", "12345678"))
        );
    }

    @Test
    void bloqueaTrasCincoFallosYDesbloqueaDespuesDeQuinceMinutos() {
        String hash = BCrypt.hashpw("ClaveValida1", BCrypt.gensalt(4));
        Usuario u = new Usuario(3L, "pablo", "pablo@feasthook.es", hash, Rol.USUARIO,
                Reputacion.inicial(), EstadoCuenta.ACTIVA, null, false, null, reloj.instant());
        when(usuarioRepository.buscarPorEmail("pablo@feasthook.es")).thenReturn(Optional.of(u));

        for (int i = 0; i < 5; i++) {
            assertThrows(CredencialesIncorrectasException.class,
                    () -> authService.iniciarSesion("pablo@feasthook.es", "incorrecta"));
        }

        // Sexto intento incluso con contraseña válida -> sigue bloqueado
        CredencialesIncorrectasException bloqueo = assertThrows(CredencialesIncorrectasException.class,
                () -> authService.iniciarSesion("pablo@feasthook.es", "ClaveValida1"));
        assertTrue(bloqueo.getMessage().contains("Demasiados intentos"));
        verify(sesionActual, never()).iniciar(any());

        // Avanzamos 15 minutos -> desbloqueado
        reloj.avanzarSegundos(15 * 60);
        Usuario autenticado = authService.iniciarSesion("pablo@feasthook.es", "ClaveValida1");
        assertEquals(3L, autenticado.getId());
        verify(sesionActual).iniciar(u);
    }

    @Test
    void rechazaCuentaSuspendidaSinAbrirSesion() {
        String hash = BCrypt.hashpw("ClaveValida1", BCrypt.gensalt(4));
        Usuario suspendido = new Usuario(9L, "troll", "troll@feasthook.es", hash, Rol.USUARIO,
                Reputacion.de(0.20), EstadoCuenta.SUSPENDIDA, "Ataque coordinado", false, null, reloj.instant());
        when(usuarioRepository.buscarPorEmail("troll@feasthook.es")).thenReturn(Optional.of(suspendido));

        CuentaSuspendidaException ex = assertThrows(CuentaSuspendidaException.class,
                () -> authService.iniciarSesion("troll@feasthook.es", "ClaveValida1"));
        assertTrue(ex.getMessage().contains("Ataque coordinado"));
        verify(sesionActual, never()).iniciar(any());
    }

    private static final class RelojMutable extends Clock {
        private Instant ahora;

        private RelojMutable(Instant inicial) {
            this.ahora = inicial;
        }

        void avanzarSegundos(long s) {
            ahora = ahora.plusSeconds(s);
        }

        @Override public ZoneId getZone() { return ZoneOffset.UTC; }
        @Override public Clock withZone(ZoneId zone) { return this; }
        @Override public Instant instant() { return ahora; }
    }
}
