package com.feasthook.servicio;

import com.feasthook.config.Configuracion;
import com.feasthook.modelo.EstadoLocal;
import com.feasthook.modelo.EstadoReporte;
import com.feasthook.modelo.Local;
import com.feasthook.modelo.Reporte;
import com.feasthook.modelo.Voto;
import com.feasthook.persistencia.ReporteRepository;
import com.feasthook.persistencia.VotoRepository;
import com.feasthook.persistencia.jdbc.TransactionManager;
import com.feasthook.util.EstadoLocalCambiado;
import com.feasthook.util.EventBus;

import java.time.Clock;
import java.time.Instant;
import java.time.ZonedDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * Reloj periódico del sistema (CU-13): cada planificador.segundos recalcula el estado
 * de los locales abiertos (aplicando el decaimiento temporal) y resuelve los reportes caducados.
 */
public class Planificador {

    private final ReporteRepository reporteRepository;
    private final VotoRepository votoRepository;
    private final LocalService localService;
    private final ReporteService reporteService;
    private final ReputacionService reputacionService;
    private final TransactionManager transactionManager;
    private final EventBus eventBus;
    private final Clock reloj;
    private final int intervaloSegundos;
    private final int tMaxMin;

    private ScheduledExecutorService executor;

    public Planificador(ReporteRepository reporteRepository,
                        VotoRepository votoRepository,
                        LocalService localService,
                        ReporteService reporteService,
                        ReputacionService reputacionService,
                        TransactionManager transactionManager,
                        EventBus eventBus,
                        Configuracion config,
                        Clock reloj) {
        this.reporteRepository = reporteRepository;
        this.votoRepository = votoRepository;
        this.localService = localService;
        this.reporteService = reporteService;
        this.reputacionService = reputacionService;
        this.transactionManager = transactionManager;
        this.eventBus = eventBus;
        this.reloj = reloj;
        this.intervaloSegundos = config.entero("planificador.segundos");
        this.tMaxMin = config.entero("consenso.tMaxMin");
    }

    public synchronized void iniciar() {
        if (executor != null && !executor.isShutdown()) {
            return;
        }
        executor = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread hilo = new Thread(r, "feasthook-planificador");
            hilo.setDaemon(true);
            return hilo;
        });
        executor.scheduleAtFixedRate(
                this::ejecutarCicloSeguro,
                intervaloSegundos,
                intervaloSegundos,
                TimeUnit.SECONDS
        );
    }

    public synchronized void detener() {
        if (executor != null) {
            executor.shutdownNow();
            executor = null;
        }
    }

    private void ejecutarCicloSeguro() {
        try {
            ejecutarCiclo();
        } catch (Exception e) {
            System.err.println("Error en el ciclo del planificador: " + e.getMessage());
        }
    }

    public void ejecutarCiclo() {
        Instant ahora = reloj.instant();
        Instant corte = ahora.minus(tMaxMin, ChronoUnit.MINUTES);

        resolverSospechososCaducados(corte);
        resolverValidosCaducados(corte);
        recalcularLocalesAbiertos(ahora);
    }

    // RN-03.3: un SOSPECHOSO sin corroborar al alcanzar t_max pasa a DESCARTADO
    private void resolverSospechososCaducados(Instant corte) {
        List<Reporte> caducados = reporteRepository.listarPorEstadoYAntesDe(EstadoReporte.SOSPECHOSO, corte);
        for (Reporte r : caducados) {
            transactionManager.enTransaccion(() -> {
                Optional<Reporte> bloqueadoOpt = reporteRepository.bloquearParaResolver(r.getId());
                if (bloqueadoOpt.isPresent() && bloqueadoOpt.get().getEstado() == EstadoReporte.SOSPECHOSO) {
                    Reporte bloqueado = bloqueadoOpt.get();
                    bloqueado.cambiarEstado(EstadoReporte.DESCARTADO);
                    reporteRepository.actualizarEstado(bloqueado.getId(), EstadoReporte.DESCARTADO);
                    reputacionService.alResolver(bloqueado);
                }
            });
        }
    }

    // CU-13: un VALIDO caducado con saldo de votos >= 0 pasa a CONSENSUADO (si no, DESCARTADO)
    private void resolverValidosCaducados(Instant corte) {
        List<Reporte> caducados = reporteRepository.listarPorEstadoYAntesDe(EstadoReporte.VALIDO, corte);
        for (Reporte r : caducados) {
            transactionManager.enTransaccion(() -> {
                Optional<Reporte> bloqueadoOpt = reporteRepository.bloquearParaResolver(r.getId());
                if (bloqueadoOpt.isPresent() && bloqueadoOpt.get().getEstado() == EstadoReporte.VALIDO) {
                    Reporte bloqueado = bloqueadoOpt.get();
                    double saldo = calcularSaldo(bloqueado.getId());
                    EstadoReporte nuevo = saldo >= 0.0 ? EstadoReporte.CONSENSUADO : EstadoReporte.DESCARTADO;
                    bloqueado.cambiarEstado(nuevo);
                    reporteRepository.actualizarEstado(bloqueado.getId(), nuevo);
                    reputacionService.alResolver(bloqueado);
                }
            });
        }
    }

    private double calcularSaldo(long reporteId) {
        double saldo = 0.0;
        for (Voto v : votoRepository.votosDelReporte(reporteId)) {
            double p = v.getPeso().doubleValue();
            saldo += v.isConfirma() ? p : -p;
        }
        return saldo;
    }

    private void recalcularLocalesAbiertos(Instant ahora) {
        ZonedDateTime ahoraZoned = ZonedDateTime.ofInstant(ahora, reloj.getZone());
        for (Local local : localService.listarActivos()) {
            if (localService.estaAbierto(local, ahoraZoned)) {
                EstadoLocal estado = reporteService.calcularEstadoActual(local.getId());
                eventBus.publicar(new EstadoLocalCambiado(local.getId(), estado));
            }
        }
    }
}
