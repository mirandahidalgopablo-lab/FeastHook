package com.feasthook.app;

import com.feasthook.config.Configuracion;
import com.feasthook.persistencia.AlertaRepository;
import com.feasthook.persistencia.CambioReputacionRepository;
import com.feasthook.persistencia.EstadoFranjaRepository;
import com.feasthook.persistencia.EventoRepository;
import com.feasthook.persistencia.FavoritoRepository;
import com.feasthook.persistencia.HorarioRepository;
import com.feasthook.persistencia.LocalRepository;
import com.feasthook.persistencia.NotificacionRepository;
import com.feasthook.persistencia.ReporteRepository;
import com.feasthook.persistencia.SimulacionRepository;
import com.feasthook.persistencia.TramoPrecioRepository;
import com.feasthook.persistencia.UsuarioRepository;
import com.feasthook.persistencia.VotoRepository;
import com.feasthook.persistencia.jdbc.DataSourceProvider;
import com.feasthook.persistencia.jdbc.JdbcAlertaRepository;
import com.feasthook.persistencia.jdbc.JdbcCambioReputacionRepository;
import com.feasthook.persistencia.jdbc.JdbcEstadoFranjaRepository;
import com.feasthook.persistencia.jdbc.JdbcEventoRepository;
import com.feasthook.persistencia.jdbc.JdbcFavoritoRepository;
import com.feasthook.persistencia.jdbc.JdbcHorarioRepository;
import com.feasthook.persistencia.jdbc.JdbcLocalRepository;
import com.feasthook.persistencia.jdbc.JdbcNotificacionRepository;
import com.feasthook.persistencia.jdbc.JdbcReporteRepository;
import com.feasthook.persistencia.jdbc.JdbcSimulacionRepository;
import com.feasthook.persistencia.jdbc.JdbcTramoPrecioRepository;
import com.feasthook.persistencia.jdbc.JdbcUsuarioRepository;
import com.feasthook.persistencia.jdbc.JdbcVotoRepository;
import com.feasthook.persistencia.jdbc.TransactionManager;
import com.feasthook.servicio.AdminService;
import com.feasthook.servicio.AlertaService;
import com.feasthook.servicio.AuthService;
import com.feasthook.servicio.ConsensoService;
import com.feasthook.servicio.FavoritoService;
import com.feasthook.servicio.GeocercaService;
import com.feasthook.servicio.HorarioService;
import com.feasthook.servicio.LocalService;
import com.feasthook.servicio.ParametrosConsenso;
import com.feasthook.servicio.Planificador;
import com.feasthook.servicio.PromotorService;
import com.feasthook.servicio.ReporteService;
import com.feasthook.servicio.ReputacionService;
import com.feasthook.servicio.SimuladorNoche;
import com.feasthook.servicio.TramoPrecioService;
import com.feasthook.servicio.VotoService;
import com.feasthook.util.EventBus;
import com.feasthook.util.RelojAplicacion;

import java.time.Clock;
import java.time.ZoneId;

/**
 * Contenedor manual de dependencias de la aplicación.
 * Construye la configuración, el pool de conexiones, el gestor de transacciones
 * y todos los repositorios JDBC.
 */
public class AppContext {

    private final Configuracion configuracion;
    private final RelojAplicacion reloj;
    private final DataSourceProvider dataSourceProvider;
    private final TransactionManager transactionManager;

    private final UsuarioRepository usuarioRepository;
    private final LocalRepository localRepository;
    private final HorarioRepository horarioRepository;
    private final TramoPrecioRepository tramoPrecioRepository;
    private final EventoRepository eventoRepository;
    private final ReporteRepository reporteRepository;
    private final VotoRepository votoRepository;
    private final CambioReputacionRepository cambioReputacionRepository;
    private final FavoritoRepository favoritoRepository;
    private final AlertaRepository alertaRepository;
    private final NotificacionRepository notificacionRepository;
    private final EstadoFranjaRepository estadoFranjaRepository;
    private final SimulacionRepository simulacionRepository;

    private final SesionActual sesionActual;
    private final EventBus eventBus;
    private final AuthService authService;
    private final HorarioService horarioService;
    private final LocalService localService;
    private final GeocercaService geocercaService;
    private final ConsensoService consensoService;
    private final ReporteService reporteService;
    private final ReputacionService reputacionService;
    private final VotoService votoService;
    private final Planificador planificador;
    private final TramoPrecioService tramoPrecioService;
    private final PromotorService promotorService;
    private final FavoritoService favoritoService;
    private final AlertaService alertaService;
    private final AdminService adminService;
    private final SimuladorNoche simuladorNoche;

    public AppContext() {
        this.configuracion = new Configuracion();
        validarParametros(configuracion);
        this.reloj = new RelojAplicacion(ZoneId.systemDefault());
        this.dataSourceProvider = new DataSourceProvider(configuracion);
        this.transactionManager = new TransactionManager(dataSourceProvider.getDataSource());

        this.usuarioRepository = new JdbcUsuarioRepository(transactionManager);
        this.localRepository = new JdbcLocalRepository(transactionManager);
        this.horarioRepository = new JdbcHorarioRepository(transactionManager);
        this.tramoPrecioRepository = new JdbcTramoPrecioRepository(transactionManager);
        this.eventoRepository = new JdbcEventoRepository(transactionManager);
        this.reporteRepository = new JdbcReporteRepository(transactionManager);
        this.votoRepository = new JdbcVotoRepository(transactionManager);
        this.cambioReputacionRepository = new JdbcCambioReputacionRepository(transactionManager);
        this.favoritoRepository = new JdbcFavoritoRepository(transactionManager);
        this.alertaRepository = new JdbcAlertaRepository(transactionManager);
        this.notificacionRepository = new JdbcNotificacionRepository(transactionManager);
        this.estadoFranjaRepository = new JdbcEstadoFranjaRepository(transactionManager);
        this.simulacionRepository = new JdbcSimulacionRepository(transactionManager);

        this.sesionActual = new SesionActual();
        this.eventBus = new EventBus();
        this.authService = new AuthService(usuarioRepository, sesionActual, reloj);
        this.horarioService = new HorarioService(horarioRepository, configuracion, reloj.getZone());
        this.horarioService.setModoPrueba(sesionActual::isModoPrueba);
        this.localService = new LocalService(
                localRepository, horarioRepository, tramoPrecioRepository, eventoRepository, horarioService);
        this.geocercaService = new GeocercaService(configuracion);
        this.consensoService = new ConsensoService(ParametrosConsenso.desde(configuracion));
        this.reputacionService = new ReputacionService(
                usuarioRepository, cambioReputacionRepository, sesionActual, configuracion, reloj);
        this.alertaService = new AlertaService(
                alertaRepository, notificacionRepository, favoritoRepository, localRepository,
                localService, transactionManager, configuracion, reloj);
        this.reporteService = new ReporteService(
                reporteRepository, localRepository, usuarioRepository,
                geocercaService, horarioService, consensoService, reputacionService, alertaService,
                transactionManager, eventBus, configuracion, reloj);
        this.reporteService.setModoPrueba(sesionActual::isModoPrueba);
        this.votoService = new VotoService(
                votoRepository, reporteRepository, localRepository, usuarioRepository,
                geocercaService, horarioService, reporteService, reputacionService,
                transactionManager, eventBus, configuracion, reloj);
        this.planificador = new Planificador(
                reporteRepository, votoRepository, localService, reporteService,
                reputacionService, transactionManager, eventBus, configuracion, reloj);
        this.tramoPrecioService = new TramoPrecioService(
                localRepository, horarioRepository, tramoPrecioRepository);
        this.promotorService = new PromotorService(
                localRepository, horarioRepository, eventoRepository, tramoPrecioService);
        this.promotorService.alModificarHorario(localService::invalidarHorarios);
        this.favoritoService = new FavoritoService(favoritoRepository, localRepository, reloj);
        this.adminService = new AdminService(
                localRepository, usuarioRepository, reporteRepository, reputacionService, transactionManager);
        this.simuladorNoche = new SimuladorNoche(
                configuracion, transactionManager, eventBus, reloj.getZone(),
                usuarioRepository, localRepository, horarioRepository, tramoPrecioRepository,
                eventoRepository, reporteRepository, votoRepository, cambioReputacionRepository,
                favoritoRepository, alertaRepository, notificacionRepository,
                estadoFranjaRepository, simulacionRepository);
    }

    private void validarParametros(Configuracion cfg) {
        if (cfg.entero("geocerca.radio") <= 0) {
            throw new IllegalStateException("geocerca.radio debe ser mayor que 0");
        }
        if (cfg.entero("consenso.vidaMediaMin") <= 0) {
            throw new IllegalStateException("consenso.vidaMediaMin debe ser mayor que 0");
        }
        if (cfg.entero("consenso.tMaxMin") <= 0) {
            throw new IllegalStateException("consenso.tMaxMin debe ser mayor que 0");
        }
        if (cfg.decimal("consenso.k") <= 0) {
            throw new IllegalStateException("consenso.k debe ser mayor que 0");
        }
        if (cfg.decimal("consenso.sMin") <= 0) {
            throw new IllegalStateException("consenso.sMin debe ser mayor que 0");
        }
    }

    public void cerrar() {
        planificador.detener();
        dataSourceProvider.cerrar();
    }

    public void setModoPrueba(boolean activo) {
        sesionActual.setModoPrueba(activo);
        reloj.activarModoPrueba(activo);
    }

    public Configuracion getConfiguracion() {
        return configuracion;
    }

    public Clock getReloj() {
        return reloj;
    }

    public TransactionManager getTransactionManager() {
        return transactionManager;
    }

    public UsuarioRepository getUsuarioRepository() {
        return usuarioRepository;
    }

    public LocalRepository getLocalRepository() {
        return localRepository;
    }

    public HorarioRepository getHorarioRepository() {
        return horarioRepository;
    }

    public TramoPrecioRepository getTramoPrecioRepository() {
        return tramoPrecioRepository;
    }

    public EventoRepository getEventoRepository() {
        return eventoRepository;
    }

    public ReporteRepository getReporteRepository() {
        return reporteRepository;
    }

    public VotoRepository getVotoRepository() {
        return votoRepository;
    }

    public CambioReputacionRepository getCambioReputacionRepository() {
        return cambioReputacionRepository;
    }

    public FavoritoRepository getFavoritoRepository() {
        return favoritoRepository;
    }

    public AlertaRepository getAlertaRepository() {
        return alertaRepository;
    }

    public NotificacionRepository getNotificacionRepository() {
        return notificacionRepository;
    }

    public EstadoFranjaRepository getEstadoFranjaRepository() {
        return estadoFranjaRepository;
    }

    public SimulacionRepository getSimulacionRepository() {
        return simulacionRepository;
    }

    public SesionActual getSesionActual() {
        return sesionActual;
    }

    public EventBus getEventBus() {
        return eventBus;
    }

    public AuthService getAuthService() {
        return authService;
    }

    public HorarioService getHorarioService() {
        return horarioService;
    }

    public LocalService getLocalService() {
        return localService;
    }

    public GeocercaService getGeocercaService() {
        return geocercaService;
    }

    public ConsensoService getConsensoService() {
        return consensoService;
    }

    public ReporteService getReporteService() {
        return reporteService;
    }

    public ReputacionService getReputacionService() {
        return reputacionService;
    }

    public VotoService getVotoService() {
        return votoService;
    }

    public Planificador getPlanificador() {
        return planificador;
    }

    public TramoPrecioService getTramoPrecioService() {
        return tramoPrecioService;
    }

    public PromotorService getPromotorService() {
        return promotorService;
    }

    public FavoritoService getFavoritoService() {
        return favoritoService;
    }

    public AlertaService getAlertaService() {
        return alertaService;
    }

    public AdminService getAdminService() {
        return adminService;
    }

    public SimuladorNoche getSimuladorNoche() {
        return simuladorNoche;
    }
}
