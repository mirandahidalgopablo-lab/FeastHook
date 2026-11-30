package com.feasthook.servicio;

import com.feasthook.config.Configuracion;
import com.feasthook.excepcion.CuentaSuspendidaException;
import com.feasthook.excepcion.DatoInvalidoException;
import com.feasthook.excepcion.LimiteVotosException;
import com.feasthook.excepcion.OperacionNoPermitidaException;
import com.feasthook.excepcion.VotoDuplicadoException;
import com.feasthook.modelo.Coordenada;
import com.feasthook.modelo.EstadoCuenta;
import com.feasthook.modelo.EstadoLocal;
import com.feasthook.modelo.EstadoReporte;
import com.feasthook.modelo.Local;
import com.feasthook.modelo.Reporte;
import com.feasthook.modelo.Rol;
import com.feasthook.modelo.Usuario;
import com.feasthook.modelo.Voto;
import com.feasthook.persistencia.LocalRepository;
import com.feasthook.persistencia.ReporteRepository;
import com.feasthook.persistencia.UsuarioRepository;
import com.feasthook.persistencia.VotoRepository;
import com.feasthook.persistencia.jdbc.TransactionManager;
import com.feasthook.util.EstadoLocalCambiado;
import com.feasthook.util.EventBus;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Emisión y validación de votos sobre reportes recientes (RN-04.3 a RN-04.5, CU-06, RNF-07).
 */
public class VotoService {

    private final VotoRepository votoRepository;
    private final ReporteRepository reporteRepository;
    private final LocalRepository localRepository;
    private final UsuarioRepository usuarioRepository;
    private final GeocercaService geocercaService;
    private final HorarioService horarioService;
    private final ReporteService reporteService;
    private final ReputacionService reputacionService;
    private final TransactionManager transactionManager;
    private final EventBus eventBus;
    private final Clock reloj;
    private final int tMaxMin;
    private final double saldoDescarte;
    private final int maxPorNoche;
    private final int corroboracionMin;
    private final int corroboracionUsuarios;

    public VotoService(VotoRepository votoRepository,
                       ReporteRepository reporteRepository,
                       LocalRepository localRepository,
                       UsuarioRepository usuarioRepository,
                       GeocercaService geocercaService,
                       HorarioService horarioService,
                       ReporteService reporteService,
                       ReputacionService reputacionService,
                       TransactionManager transactionManager,
                       EventBus eventBus,
                       Configuracion config,
                       Clock reloj) {
        this.votoRepository = votoRepository;
        this.reporteRepository = reporteRepository;
        this.localRepository = localRepository;
        this.usuarioRepository = usuarioRepository;
        this.geocercaService = geocercaService;
        this.horarioService = horarioService;
        this.reporteService = reporteService;
        this.reputacionService = reputacionService;
        this.transactionManager = transactionManager;
        this.eventBus = eventBus;
        this.reloj = reloj;
        this.tMaxMin = config.entero("consenso.tMaxMin");
        this.saldoDescarte = config.decimal("voto.saldoDescarte");
        this.maxPorNoche = config.entero("voto.maxPorNoche");
        this.corroboracionMin = config.entero("consenso.corroboracionMin");
        this.corroboracionUsuarios = config.entero("consenso.corroboracionUsuarios");
    }

    /**
     * Registra un voto (confirmar o desmentir) y resuelve el reporte si alcanza el saldo de descarte,
     * todo dentro de una única transacción (RNF-07, CL-11).
     */
    public Voto votar(Usuario votante, long reporteId, Coordenada posicion, double precisionMetros, boolean confirma) {
        validarUsuarioPuedeVotar(votante);
        Instant ahora = reloj.instant();

        ResultadoVoto resultado = transactionManager.enTransaccion(() -> {
            // CL-11: bloqueo de fila para evitar que dos votos simultáneos resuelvan dos veces
            Reporte reporte = reporteRepository.bloquearParaResolver(reporteId)
                    .orElseThrow(() -> new DatoInvalidoException("El reporte ya no existe"));

            // RN-04.3 / CL-22: nadie puede votar su propio reporte
            if (reporte.getUsuarioId().equals(votante.getId())) {
                throw new OperacionNoPermitidaException("No puedes votar tu propio reporte");
            }

            // RN-04.3 / CL-14: el reporte debe tener menos de t_max minutos
            if (reporte.edadMinutos(ahora) >= tMaxMin) {
                throw new DatoInvalidoException("Este reporte ha caducado y ya no admite votos");
            }

            if (reporte.getEstado() == EstadoReporte.CONSENSUADO
                    || reporte.getEstado() == EstadoReporte.DESCARTADO) {
                throw new DatoInvalidoException("Este reporte ya está resuelto");
            }

            Local local = localRepository.buscarPorId(reporte.getLocalId())
                    .orElseThrow(() -> new DatoInvalidoException("El local del reporte ya no existe"));

            // RN-04.3: el votante debe estar dentro de la geocerca del local
            geocercaService.validarPresencia(posicion, precisionMetros, local);

            // RN-04.3 / CL-09: como máximo un voto por usuario y reporte
            if (votoRepository.existeVoto(reporteId, votante.getId())) {
                throw new VotoDuplicadoException();
            }

            // RN-04.5: máximo 20 votos por noche operativa
            LocalDate nocheActual = horarioService.nocheOperativa(ahora);
            int votosEnNoche = votoRepository.contarDeUsuarioEnNoche(votante.getId(), nocheActual);
            if (votosEnNoche >= maxPorNoche) {
                throw new LimiteVotosException(maxPorNoche);
            }

            // RN-04.4: el peso del voto es la reputación actual del votante
            Usuario votanteActual = usuarioRepository.buscarPorId(votante.getId())
                    .orElseThrow(() -> new DatoInvalidoException("Usuario no encontrado"));

            Voto nuevo = new Voto(
                    null,
                    reporteId,
                    votanteActual.getId(),
                    ahora,
                    confirma,
                    votanteActual.getReputacion().valor()
            );
            Voto guardado = votoRepository.guardar(nuevo);

            boolean cambioEstado = evaluarCambioEstadoPorVotos(reporte);
            return new ResultadoVoto(guardado, reporte.getLocalId(), cambioEstado);
        });

        if (resultado.cambioEstado()) {
            EstadoLocal nuevoEstado = reporteService.calcularEstadoActual(resultado.localId());
            eventBus.publicar(new EstadoLocalCambiado(resultado.localId(), nuevoEstado));
        }
        return resultado.voto();
    }

    public List<Voto> votosDelReporte(long reporteId) {
        return votoRepository.votosDelReporte(reporteId);
    }

    public double calcularSaldo(long reporteId) {
        double saldo = 0.0;
        for (Voto v : votoRepository.votosDelReporte(reporteId)) {
            double p = v.getPeso().doubleValue();
            saldo += v.isConfirma() ? p : -p;
        }
        return saldo;
    }

    public boolean yaVoto(long reporteId, long usuarioId) {
        return votoRepository.existeVoto(reporteId, usuarioId);
    }

    private boolean evaluarCambioEstadoPorVotos(Reporte reporte) {
        if (reporte.getEstado() == EstadoReporte.VALIDO) {
            double saldo = calcularSaldo(reporte.getId());
            // RN-04.4: un reporte VALIDO con saldo ponderado <= -2.0 pasa a DESCARTADO
            if (saldo <= saldoDescarte) {
                reporte.cambiarEstado(EstadoReporte.DESCARTADO);
                reporteRepository.actualizarEstado(reporte.getId(), EstadoReporte.DESCARTADO);
                reputacionService.alResolver(reporte);
                return true;
            }
            return false;
        }

        // CU-06 / RN-03.3: un reporte SOSPECHOSO con 2 confirmaciones dentro de 20 min pasa a CONSENSUADO
        if (reporte.getEstado() == EstadoReporte.SOSPECHOSO) {
            Instant finVentana = reporte.getInstante().plus(corroboracionMin, ChronoUnit.MINUTES);
            Set<Long> confirmadores = new HashSet<>();
            for (Voto v : votoRepository.votosDelReporte(reporte.getId())) {
                if (v.isConfirma() && !v.getInstante().isAfter(finVentana)) {
                    confirmadores.add(v.getUsuarioId());
                }
            }
            if (confirmadores.size() >= corroboracionUsuarios) {
                reporte.cambiarEstado(EstadoReporte.CONSENSUADO);
                reporteRepository.actualizarEstado(reporte.getId(), EstadoReporte.CONSENSUADO);
                reputacionService.alResolver(reporte);
                return true;
            }
        }
        return false;
    }

    private void validarUsuarioPuedeVotar(Usuario usuario) {
        if (usuario == null) {
            throw new OperacionNoPermitidaException("Debes iniciar sesión para votar reportes");
        }
        if (usuario.getEstado() == EstadoCuenta.SUSPENDIDA) {
            throw new CuentaSuspendidaException(usuario.getMotivoSuspension());
        }
        if (usuario.getRol() == Rol.PROMOTOR || !usuario.puedeReportar()) {
            throw new OperacionNoPermitidaException("Tu cuenta no tiene permiso para votar reportes");
        }
    }

    private record ResultadoVoto(Voto voto, long localId, boolean cambioEstado) {
    }
}
