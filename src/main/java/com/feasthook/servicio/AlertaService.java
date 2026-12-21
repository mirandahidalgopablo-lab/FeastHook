package com.feasthook.servicio;

import com.feasthook.config.Configuracion;
import com.feasthook.modelo.Alerta;
import com.feasthook.modelo.EstadoLocal;
import com.feasthook.modelo.Local;
import com.feasthook.modelo.Notificacion;
import com.feasthook.modelo.Reporte;
import com.feasthook.modelo.TipoAlerta;
import com.feasthook.modelo.TramoPrecio;
import com.feasthook.persistencia.AlertaRepository;
import com.feasthook.persistencia.FavoritoRepository;
import com.feasthook.persistencia.LocalRepository;
import com.feasthook.persistencia.NotificacionRepository;
import com.feasthook.persistencia.jdbc.TransactionManager;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZonedDateTime;
import java.time.temporal.ChronoUnit;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Evalúa y gestiona las alertas automáticas de cada local (RN-05.3, RN-05.4, RF-21, RF-22).
 * Garantiza como máximo una alerta activa por local y tipo mediante bloqueo de fila (SELECT ... FOR UPDATE).
 */
public class AlertaService {

    private final AlertaRepository alertaRepository;
    private final NotificacionRepository notificacionRepository;
    private final FavoritoRepository favoritoRepository;
    private final LocalRepository localRepository;
    private final LocalService localService;
    private final TransactionManager transactionManager;
    private final Clock reloj;

    private final BigDecimal precioFactor;
    private final int precioVentanaMin;
    private final int precioMinReportes;
    private final BigDecimal precioDiferenciaMax;
    private final double vacioFiabilidad;

    public AlertaService(AlertaRepository alertaRepository,
                         NotificacionRepository notificacionRepository,
                         FavoritoRepository favoritoRepository,
                         LocalRepository localRepository,
                         LocalService localService,
                         TransactionManager transactionManager,
                         Configuracion config,
                         Clock reloj) {
        this.alertaRepository = alertaRepository;
        this.notificacionRepository = notificacionRepository;
        this.favoritoRepository = favoritoRepository;
        this.localRepository = localRepository;
        this.localService = localService;
        this.transactionManager = transactionManager;
        this.reloj = reloj;
        this.precioFactor = new BigDecimal(config.texto("alerta.precioFactor"));
        this.precioVentanaMin = config.entero("alerta.precioVentanaMin");
        this.precioMinReportes = config.entero("alerta.precioMinReportes");
        this.precioDiferenciaMax = new BigDecimal(config.texto("alerta.precioDiferenciaMax"));
        this.vacioFiabilidad = config.decimal("alerta.vacioFiabilidad");
    }

    public void evaluar(Local local, EstadoLocal estado, List<Reporte> reportes) {
        if (local == null) {
            return;
        }
        Instant ahora = reloj.instant();
        ZonedDateTime ahoraZoned = ZonedDateTime.ofInstant(ahora, reloj.getZone());

        transactionManager.enTransaccion(() -> {
            // Bloqueo sobre el local para asegurar como máximo una alerta activa por tipo
            if (localRepository.bloquearPorId(local.getId()).isEmpty()) {
                return;
            }
            evaluarDiscrepanciaPrecio(local, reportes, ahora, ahoraZoned);
            evaluarLocalVacio(local, estado, ahora);
        });
    }

    public List<Notificacion> listarNotificaciones(long usuarioId) {
        return notificacionRepository.listarPorUsuario(usuarioId);
    }

    public int contarNoLeidas(long usuarioId) {
        return notificacionRepository.contarNoLeidas(usuarioId);
    }

    public void marcarLeida(long notificacionId) {
        notificacionRepository.marcarLeida(notificacionId);
    }

    public Optional<Alerta> buscarAlerta(long alertaId) {
        return alertaRepository.buscarPorId(alertaId);
    }

    // RN-05.3: >= 3 reportes válidos de autores distintos en los últimos 60 min
    // con precio >= oficial * 1.10 y diferencia entre ellos <= 10 %
    private void evaluarDiscrepanciaPrecio(Local local, List<Reporte> reportes,
                                           Instant ahora, ZonedDateTime ahoraZoned) {
        Optional<TramoPrecio> tramoOpt = localService.tramoVigente(local.getId(), ahoraZoned);
        if (tramoOpt.isEmpty() || reportes == null) {
            cerrarSiActiva(local.getId(), TipoAlerta.DISCREPANCIA_PRECIO, ahora);
            return;
        }

        BigDecimal precioOficial = tramoOpt.get().getPrecioEntrada();
        BigDecimal umbralMinimo = precioOficial.multiply(precioFactor);
        Instant desde = ahora.minus(precioVentanaMin, ChronoUnit.MINUTES);

        Map<Long, BigDecimal> preciosPorAutor = new HashMap<>();
        for (Reporte r : reportes) {
            if (!r.cuentaParaConsenso() || r.getPrecioEntrada() == null || r.getInstante().isBefore(desde)) {
                continue;
            }
            BigDecimal reportado = r.getPrecioEntrada();
            boolean superaOficial = precioOficial.compareTo(BigDecimal.ZERO) == 0
                    ? reportado.compareTo(BigDecimal.ZERO) > 0
                    : reportado.compareTo(umbralMinimo) >= 0;
            if (superaOficial) {
                preciosPorAutor.putIfAbsent(r.getUsuarioId(), reportado);
            }
        }

        if (preciosPorAutor.size() < precioMinReportes) {
            cerrarSiActiva(local.getId(), TipoAlerta.DISCREPANCIA_PRECIO, ahora);
            return;
        }

        BigDecimal min = null;
        BigDecimal max = null;
        BigDecimal suma = BigDecimal.ZERO;
        for (BigDecimal p : preciosPorAutor.values()) {
            min = min == null || p.compareTo(min) < 0 ? p : min;
            max = max == null || p.compareTo(max) > 0 ? p : max;
            suma = suma.add(p);
        }

        BigDecimal toleranciaDispersion = max.multiply(precioDiferenciaMax);
        if (max.compareTo(BigDecimal.ZERO) > 0 && max.subtract(min).compareTo(toleranciaDispersion) <= 0) {
            double media = suma.doubleValue() / preciosPorAutor.size();
            String valor = String.format("Oficial %.2f € · Reportado ~%.2f €", precioOficial, media);
            abrirSiNoExiste(local.getId(), TipoAlerta.DISCREPANCIA_PRECIO, valor, ahora);
        } else {
            cerrarSiActiva(local.getId(), TipoAlerta.DISCREPANCIA_PRECIO, ahora);
        }
    }

    // RN-05.4: mediana de aforo <= 1, cola 0 y F >= 70 %
    private void evaluarLocalVacio(Local local, EstadoLocal estado, Instant ahora) {
        boolean vacio = estado != null
                && estado.suficiente()
                && estado.nivelAforo() != null
                && estado.nivelAforo() <= 1
                && (estado.colaMin() == null || estado.colaMin() == 0)
                && estado.fiabilidad() >= vacioFiabilidad;

        if (vacio) {
            long pct = Math.round(estado.fiabilidad() * 100);
            String valor = String.format("Aforo %d/5 · fiabilidad %d %%", estado.nivelAforo(), pct);
            abrirSiNoExiste(local.getId(), TipoAlerta.LOCAL_VACIO, valor, ahora);
        } else {
            cerrarSiActiva(local.getId(), TipoAlerta.LOCAL_VACIO, ahora);
        }
    }

    private void abrirSiNoExiste(long localId, TipoAlerta tipo, String valorDetectado, Instant ahora) {
        if (alertaRepository.buscarActiva(localId, tipo).isPresent()) {
            return;
        }
        Alerta nueva = alertaRepository.guardar(new Alerta(null, localId, tipo, ahora, null, valorDetectado));
        for (Long usuarioId : favoritoRepository.listarUsuariosConFavorito(localId)) {
            notificacionRepository.guardar(new Notificacion(null, nueva.getId(), usuarioId, false, ahora));
        }
    }

    private void cerrarSiActiva(long localId, TipoAlerta tipo, Instant ahora) {
        alertaRepository.buscarActiva(localId, tipo)
                .ifPresent(activa -> alertaRepository.cerrar(activa.getId(), ahora));
    }
}
