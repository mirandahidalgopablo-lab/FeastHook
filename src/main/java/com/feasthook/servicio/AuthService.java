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
import org.mindrot.jbcrypt.BCrypt;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * Gestión de registro, autenticación BCrypt y sesión actual (RF-01, RF-02, RNF-01).
 */
public class AuthService {

    private static final int COSTE_BCRYPT = 10;
    private static final int LONGITUD_MIN_PASSWORD = 8;
    private static final int MAX_INTENTOS_FALLIDOS = 5;
    private static final Duration DURACION_BLOQUEO = Duration.ofMinutes(15);
    private static final Pattern PATRON_EMAIL = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");

    private final UsuarioRepository usuarioRepository;
    private final SesionActual sesionActual;
    private final Clock reloj;
    private final Map<String, EstadoIntentos> intentosPorEmail = new HashMap<>();

    public AuthService(UsuarioRepository usuarioRepository, SesionActual sesionActual, Clock reloj) {
        this.usuarioRepository = usuarioRepository;
        this.sesionActual = sesionActual;
        this.reloj = reloj;
    }

    public Usuario registrar(String alias, String email, String password) {
        String aliasLimpio = alias == null ? "" : alias.trim();
        String emailLimpio = email == null ? "" : email.trim().toLowerCase();

        if (aliasLimpio.length() < 3 || aliasLimpio.length() > 50) {
            throw new DatoInvalidoException("El alias debe tener entre 3 y 50 caracteres");
        }
        if (!PATRON_EMAIL.matcher(emailLimpio).matches()) {
            throw new DatoInvalidoException("El formato del correo electrónico no es válido");
        }
        // CL-06: contraseña mínima de 8 caracteres en el registro
        if (password == null || password.length() < LONGITUD_MIN_PASSWORD) {
            throw new DatoInvalidoException("La contraseña debe tener al menos " + LONGITUD_MIN_PASSWORD + " caracteres");
        }

        // CL-07: mensaje genérico para no revelar qué alias o correo concreto existe
        if (usuarioRepository.buscarPorEmail(emailLimpio).isPresent()
                || usuarioRepository.buscarPorAlias(aliasLimpio).isPresent()) {
            throw new DatoInvalidoException("No se ha podido completar el registro: el alias o el correo ya están en uso");
        }

        // RNF-01: hash BCrypt con sal y coste 10
        String hash = BCrypt.hashpw(password, BCrypt.gensalt(COSTE_BCRYPT));
        Usuario nuevo = new Usuario(
                null,
                aliasLimpio,
                emailLimpio,
                hash,
                Rol.USUARIO,
                Reputacion.inicial(),
                EstadoCuenta.ACTIVA,
                null,
                false,
                null,
                reloj.instant()
        );
        return usuarioRepository.guardar(nuevo);
    }

    public Usuario iniciarSesion(String email, String password) {
        String emailLimpio = email == null ? "" : email.trim().toLowerCase();
        if (emailLimpio.isEmpty() || password == null || password.isEmpty()) {
            throw new CredencialesIncorrectasException("Introduce tu correo y contraseña");
        }

        Instant ahora = reloj.instant();
        EstadoIntentos estado = intentosPorEmail.get(emailLimpio);
        if (estado != null && estado.bloqueadoHasta != null && ahora.isBefore(estado.bloqueadoHasta)) {
            throw new CredencialesIncorrectasException(
                    "Demasiados intentos fallidos. Inténtalo de nuevo dentro de unos minutos");
        }

        Optional<Usuario> encontrado = usuarioRepository.buscarPorEmail(emailLimpio);
        if (encontrado.isEmpty() || !BCrypt.checkpw(password, encontrado.get().getPasswordHash())) {
            registrarFallo(emailLimpio, ahora);
            throw new CredencialesIncorrectasException("Credenciales incorrectas");
        }

        intentosPorEmail.remove(emailLimpio);
        Usuario usuario = encontrado.get();

        // CL-19: las cuentas suspendidas no pueden acceder
        if (usuario.getEstado() == EstadoCuenta.SUSPENDIDA) {
            throw new CuentaSuspendidaException(usuario.getMotivoSuspension());
        }

        sesionActual.iniciar(usuario);
        return usuario;
    }

    public void cerrarSesion() {
        sesionActual.cerrar();
    }

    private void registrarFallo(String email, Instant ahora) {
        EstadoIntentos estado = intentosPorEmail.computeIfAbsent(email, k -> new EstadoIntentos());
        if (estado.bloqueadoHasta != null && !ahora.isBefore(estado.bloqueadoHasta)) {
            estado.fallos = 0;
            estado.bloqueadoHasta = null;
        }
        estado.fallos++;
        // CL-12: tras 5 fallos seguidos, bloqueo temporal de 15 minutos
        if (estado.fallos >= MAX_INTENTOS_FALLIDOS) {
            estado.bloqueadoHasta = ahora.plus(DURACION_BLOQUEO);
        }
    }

    private static class EstadoIntentos {
        int fallos;
        Instant bloqueadoHasta;
    }
}
