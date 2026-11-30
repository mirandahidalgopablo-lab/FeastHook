package com.feasthook.servicio;

import com.feasthook.config.Configuracion;
import com.feasthook.excepcion.CuentaSuspendidaException;
import com.feasthook.excepcion.DatoInvalidoException;
import com.feasthook.excepcion.IntervaloMinimoException;
import com.feasthook.excepcion.LocalCerradoException;
import com.feasthook.excepcion.OperacionNoPermitidaException;
import com.feasthook.modelo.Coordenada;
import com.feasthook.modelo.EstadoCuenta;
import com.feasthook.modelo.EstadoLocal;
import com.feasthook.modelo.EstadoReporte;
import com.feasthook.modelo.Local;
import com.feasthook.modelo.Reporte;
import com.feasthook.modelo.Reputacion;
import com.feasthook.modelo.Rol;
import com.feasthook.modelo.Usuario;
import com.feasthook.persistencia.LocalRepository;
import com.feasthook.persistencia.ReporteRepository;
import com.feasthook.persistencia.UsuarioRepository;
import com.feasthook.persistencia.jdbc.TransactionManager;
import com.feasthook.util.EstadoLocalCambiado;
import com.feasthook.util.EventBus;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZonedDateTime;
import java.time.temporal.ChronoUnit;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Emisión de reportes con todas las validaciones de RN-01, detección RN-03
 * y cálculo del estado actual del local (CU-05, RF-14, RF-17).
 */
public class ReporteService {

    private static final BigDecimal PRECIO_MAX = new BigDecimal("100");
    private static final int COLA_MAX_MIN = 240;

    private final ReporteRepository reporteRepository;
    private final LocalRepository localRepository;
    private final UsuarioRepository usuarioRepository;
    private final GeocercaService geocercaService;
    private final HorarioService horarioService;
    private final ConsensoService consensoService;
    private final ReputacionService reputacionService;
    private final AlertaService alertaService;
    private final TransactionManager transactionManager;
    private final EventBus eventBus;
    private final Clock reloj;
    private final int intervaloMin;
    private final int tMaxMin;
    private final int corroboracionMin;
    private final int corroboracionUsuarios;

    public ReporteService(ReporteRepository reporteRepository,
                          LocalRepository localRepository,
                          UsuarioRepository usuarioRepository,
                          GeocercaService geocercaService,
                          HorarioService horarioService,
                          ConsensoService consensoService,
                          ReputacionService reputacionService,
                          AlertaService alertaService,
                          TransactionManager transactionManager,
                          EventBus eventBus,
                          Configuracion config,
                          Clock reloj) {
        this.reporteRepository = reporteRepository;
        this.localRepository = localRepository;
        this.usuarioRepository = usuarioRepository;
        this.geocercaService = geocercaService;
        this.horarioService = horarioService;
        this.consensoService = consensoService;
        this.reputacionService = reputacionService;
        this.alertaService = alertaService;
        this.transactionManager = transactionManager;
        this.eventBus = eventBus;
        this.reloj = reloj;
        this.intervaloMin = config.entero("reporte.intervaloMin");
        this.tMaxMin = config.entero("consenso.tMaxMin");
        this.corroboracionMin = config.entero("consenso.corroboracionMin");
        this.corroboracionUsuarios = config.entero("consenso.corroboracionUsuarios");
    }

    public Reporte emitir(Usuario usuario, long localId, Coordenada posicion, double precisionMetros, DatosReporte datos) {
        return emitir(usuario, localId, posicion, precisionMetros, datos, null, null);
    }

    public Reporte emitir(Usuario usuario, long localId, Coordenada posicion, double precisionMetros,
                          DatosReporte datos, Long simulacionId, Boolean esMalicioso) {
        // 1. RN-01.6: validar rol y cuenta activa
        validarUsuarioPuedeReportar(usuario);

        // 2. Validar rangos y al menos un dato (CL-01, CL-02, E-06)
        validarDatos(datos);

        Instant ahora = reloj.instant();
        ZonedDateTime ahoraZoned = ZonedDateTime.ofInstant(ahora, reloj.getZone());

        // 3. Buscar local activo (CL-13)
        Local local = localRepository.buscarPorId(localId)
                .filter(Local::isActivo)
                .orElseThrow(() -> new DatoInvalidoException("El local seleccionado no está disponible"));

        // 4. RN-01.3: el local debe estar abierto según su horario
        if (!horarioService.estaAbierto(local, ahoraZoned)) {
            throw new LocalCerradoException("El local '" + local.getNombre() + "' está cerrado en este momento");
        }

        // 5. RN-01.1 y RN-01.2: geocerca y precisión (descarta la coordenada, conserva distancia)
        double distanciaM = geocercaService.validarPresencia(posicion, precisionMetros, local);

        // 6. RN-01.4: intervalo mínimo de 15 min sobre el mismo local
        Optional<Reporte> ultimoMismoLocal = reporteRepository.ultimoDeUsuarioEnLocal(usuario.getId(), localId);
        if (ultimoMismoLocal.isPresent()) {
            long segundosTranscurridos = Duration.between(ultimoMismoLocal.get().getInstante(), ahora).toSeconds();
            long minSegundos = intervaloMin * 60L;
            if (segundosTranscurridos < minSegundos) {
                long faltanMin = Math.max(1, (minSegundos - segundosTranscurridos + 59) / 60);
                throw new IntervaloMinimoException(
                        "Ya reportaste sobre este local hace poco. Espera " + faltanMin + " min para repetir.");
            }
        }

        // 7. RN-01.5: desplazamiento imposible respecto al último reporte en otro local
        Optional<Reporte> ultimoGeneral = reporteRepository.ultimoDeUsuario(usuario.getId());
        if (ultimoGeneral.isPresent() && !ultimoGeneral.get().getLocalId().equals(localId)) {
            Reporte previo = ultimoGeneral.get();
            Local localAnterior = localRepository.buscarPorId(previo.getLocalId()).orElse(null);
            geocercaService.validarDesplazamiento(local, localAnterior, previo.getInstante(), ahora);
        }

        // 8. Noche operativa (CL-27: los reportes de noches anteriores no cuentan)
        LocalDate nocheOperativa = horarioService.nocheOperativa(ahora);
        Instant desde = ahora.minus(tMaxMin, ChronoUnit.MINUTES);

        ResultadoEmision resultado = transactionManager.enTransaccion(() -> {
            List<Reporte> recientes = reporteRepository.recientesDeLocalEnNoche(localId, nocheOperativa, desde);
            Map<Long, Reputacion> reputaciones = cargarReputaciones(recientes);

            Reporte candidato = new Reporte(
                    null,
                    usuario.getId(),
                    localId,
                    ahora,
                    nocheOperativa,
                    datos.nivelAforo(),
                    datos.colaMin(),
                    datos.precioEntrada(),
                    datos.precioCopa(),
                    distanciaM,
                    EstadoReporte.VALIDO,
                    simulacionId,
                    esMalicioso
            );

            // 9. RN-03: determinar si es SOSPECHOSO o VALIDO
            boolean anomalo = consensoService.esAnomalo(
                    candidato, recientes, reputaciones, usuario.getReputacion(), ahora);
            candidato.cambiarEstado(anomalo ? EstadoReporte.SOSPECHOSO : EstadoReporte.VALIDO);

            Reporte guardado = reporteRepository.guardar(candidato);
            boolean huboCorroboracion = corroborarSospechosos(ahora, recientes, guardado);
            return new ResultadoEmision(guardado, huboCorroboracion);
        });

        // FA-02: si es VALIDO o se corroboró un sospechoso, recalculamos estado, evaluamos alertas y avisamos al mapa
        if (resultado.guardado().getEstado() == EstadoReporte.VALIDO || resultado.huboCorroboracion()) {
            recalcularYEvaluarAlertas(localId);
        }
        return resultado.guardado();
    }

    public EstadoLocal recalcularYEvaluarAlertas(long localId) {
        Instant ahora = reloj.instant();
        LocalDate nocheOperativa = horarioService.nocheOperativa(ahora);
        Instant desde = ahora.minus(tMaxMin, ChronoUnit.MINUTES);
        List<Reporte> recientes = reporteRepository.recientesDeLocalEnNoche(localId, nocheOperativa, desde);
        Map<Long, Reputacion> reputaciones = cargarReputaciones(recientes);
        EstadoLocal estado = consensoService.calcular(recientes, reputaciones, ahora);

        localRepository.buscarPorId(localId)
                .ifPresent(local -> alertaService.evaluar(local, estado, recientes));
        eventBus.publicar(new EstadoLocalCambiado(localId, estado));
        return estado;
    }

    /**
     * RN-03.3: revisa los SOSPECHOSO de los últimos 20 min del local; si al menos 2 usuarios
     * distintos los corroboran con reportes dentro de δ, pasan a CONSENSUADO en la misma transacción.
     */
    private boolean corroborarSospechosos(Instant ahora, List<Reporte> recientes, Reporte nuevo) {
        if (nuevo.getEstado() != EstadoReporte.VALIDO) {
            return false;
        }
        Instant limiteVentana = ahora.minus(corroboracionMin, ChronoUnit.MINUTES);
        boolean algunoCorroborado = false;

        for (Reporte sospechoso : recientes) {
            if (sospechoso.getEstado() != EstadoReporte.SOSPECHOSO) {
                continue;
            }
            if (sospechoso.getInstante().isBefore(limiteVentana)) {
                continue;
            }
            if (!consensoService.dentroDeTolerancia(sospechoso, nuevo)) {
                continue;
            }

            Set<Long> corroboradores = new HashSet<>();
            if (!nuevo.getUsuarioId().equals(sospechoso.getUsuarioId())) {
                corroboradores.add(nuevo.getUsuarioId());
            }
            for (Reporte otro : recientes) {
                if (otro.getId().equals(sospechoso.getId())
                        || otro.getEstado() == EstadoReporte.DESCARTADO
                        || otro.getUsuarioId().equals(sospechoso.getUsuarioId())) {
                    continue;
                }
                Instant finVentanaSospechoso = sospechoso.getInstante().plus(corroboracionMin, ChronoUnit.MINUTES);
                if (!otro.getInstante().isBefore(sospechoso.getInstante())
                        && !otro.getInstante().isAfter(finVentanaSospechoso)
                        && consensoService.dentroDeTolerancia(sospechoso, otro)) {
                    corroboradores.add(otro.getUsuarioId());
                }
            }

            if (corroboradores.size() >= corroboracionUsuarios) {
                Optional<Reporte> bloqueadoOpt = reporteRepository.bloquearParaResolver(sospechoso.getId());
                if (bloqueadoOpt.isPresent() && bloqueadoOpt.get().getEstado() == EstadoReporte.SOSPECHOSO) {
                    Reporte bloqueado = bloqueadoOpt.get();
                    bloqueado.cambiarEstado(EstadoReporte.CONSENSUADO);
                    reporteRepository.actualizarEstado(bloqueado.getId(), EstadoReporte.CONSENSUADO);
                    reputacionService.alResolver(bloqueado);
                    algunoCorroborado = true;
                }
            }
        }
        return algunoCorroborado;
    }

    private record ResultadoEmision(Reporte guardado, boolean huboCorroboracion) {
    }

    public EstadoLocal calcularEstadoActual(long localId) {
        Instant ahora = reloj.instant();
        LocalDate nocheOperativa = horarioService.nocheOperativa(ahora);
        Instant desde = ahora.minus(tMaxMin, ChronoUnit.MINUTES);
        List<Reporte> recientes = reporteRepository.recientesDeLocalEnNoche(localId, nocheOperativa, desde);
        Map<Long, Reputacion> reputaciones = cargarReputaciones(recientes);
        return consensoService.calcular(recientes, reputaciones, ahora);
    }

    public List<Reporte> recientesDeLocalEnNoche(long localId) {
        Instant ahora = reloj.instant();
        LocalDate nocheOperativa = horarioService.nocheOperativa(ahora);
        Instant desde = ahora.minus(tMaxMin, ChronoUnit.MINUTES);
        return reporteRepository.recientesDeLocalEnNoche(localId, nocheOperativa, desde);
    }

    public List<Reporte> listarDeUsuario(long usuarioId) {
        return reporteRepository.listarPorUsuario(usuarioId);
    }

    private Map<Long, Reputacion> cargarReputaciones(List<Reporte> reportes) {
        Map<Long, Reputacion> mapa = new HashMap<>();
        for (Reporte r : reportes) {
            Long uid = r.getUsuarioId();
            if (uid != null && !mapa.containsKey(uid)) {
                usuarioRepository.buscarPorId(uid)
                        .ifPresent(u -> mapa.put(uid, u.getReputacion()));
            }
        }
        return mapa;
    }

    private void validarUsuarioPuedeReportar(Usuario usuario) {
        if (usuario == null) {
            throw new OperacionNoPermitidaException("Debes iniciar sesión para emitir un reporte");
        }
        if (usuario.getEstado() == EstadoCuenta.SUSPENDIDA) {
            throw new CuentaSuspendidaException(usuario.getMotivoSuspension());
        }
        if (usuario.getRol() == Rol.PROMOTOR || !usuario.puedeReportar()) {
            throw new OperacionNoPermitidaException("Tu cuenta no tiene permiso para emitir reportes");
        }
    }

    private void validarDatos(DatosReporte datos) {
        if (datos == null || !datos.tieneAlgunDato()) {
            throw new DatoInvalidoException("Indica al menos un dato para enviar el reporte");
        }
        if (datos.nivelAforo() != null && (datos.nivelAforo() < 1 || datos.nivelAforo() > 5)) {
            throw new DatoInvalidoException("El nivel de aforo debe estar entre 1 y 5");
        }
        if (datos.colaMin() != null && (datos.colaMin() < 0 || datos.colaMin() > COLA_MAX_MIN)) {
            throw new DatoInvalidoException("El tiempo de cola debe estar entre 0 y " + COLA_MAX_MIN + " minutos");
        }
        validarPrecio(datos.precioEntrada(), "precio de entrada");
        validarPrecio(datos.precioCopa(), "precio de la copa");
    }

    private void validarPrecio(BigDecimal precio, String campo) {
        if (precio == null) {
            return;
        }
        if (precio.compareTo(BigDecimal.ZERO) < 0 || precio.compareTo(PRECIO_MAX) > 0) {
            throw new DatoInvalidoException("El " + campo + " debe estar entre 0 y 100 €");
        }
    }
}
