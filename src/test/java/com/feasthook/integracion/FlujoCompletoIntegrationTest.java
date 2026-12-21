package com.feasthook.integracion;

import com.feasthook.app.SesionActual;
import com.feasthook.config.Configuracion;
import com.feasthook.modelo.Alerta;
import com.feasthook.modelo.CambioReputacion;
import com.feasthook.modelo.Coordenada;
import com.feasthook.modelo.EstadoLocal;
import com.feasthook.modelo.EstadoReporte;
import com.feasthook.modelo.Horario;
import com.feasthook.modelo.Local;
import com.feasthook.modelo.Notificacion;
import com.feasthook.modelo.Reporte;
import com.feasthook.modelo.Reputacion;
import com.feasthook.modelo.TipoAlerta;
import com.feasthook.modelo.TipoLocal;
import com.feasthook.modelo.TramoPrecio;
import com.feasthook.modelo.Usuario;
import com.feasthook.persistencia.jdbc.JdbcAlertaRepository;
import com.feasthook.persistencia.jdbc.JdbcCambioReputacionRepository;
import com.feasthook.persistencia.jdbc.JdbcEventoRepository;
import com.feasthook.persistencia.jdbc.JdbcFavoritoRepository;
import com.feasthook.persistencia.jdbc.JdbcHorarioRepository;
import com.feasthook.persistencia.jdbc.JdbcLocalRepository;
import com.feasthook.persistencia.jdbc.JdbcNotificacionRepository;
import com.feasthook.persistencia.jdbc.JdbcReporteRepository;
import com.feasthook.persistencia.jdbc.JdbcTramoPrecioRepository;
import com.feasthook.persistencia.jdbc.JdbcUsuarioRepository;
import com.feasthook.persistencia.jdbc.JdbcVotoRepository;
import com.feasthook.persistencia.jdbc.TransactionManager;
import com.feasthook.servicio.AlertaService;
import com.feasthook.servicio.AuthService;
import com.feasthook.servicio.ConsensoService;
import com.feasthook.servicio.DatosReporte;
import com.feasthook.servicio.FavoritoService;
import com.feasthook.servicio.GeocercaService;
import com.feasthook.servicio.HorarioService;
import com.feasthook.servicio.LocalService;
import com.feasthook.servicio.ParametrosConsenso;
import com.feasthook.servicio.ReporteService;
import com.feasthook.servicio.ReputacionService;
import com.feasthook.servicio.VotoService;
import com.feasthook.util.EstadoLocalCambiado;
import com.feasthook.util.EventBus;
import org.h2.jdbcx.JdbcDataSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.Statement;
import java.time.Clock;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Prueba de integración real entre servicios, TransactionManager, EventBus y
 * repositorios JDBC sobre una base de datos H2 en memoria (sin datos reales).
 */
class FlujoCompletoIntegrationTest {

    private TransactionManager tm;
    private JdbcUsuarioRepository usuarioRepo;
    private JdbcLocalRepository localRepo;
    private JdbcHorarioRepository horarioRepo;
    private JdbcTramoPrecioRepository tramoRepo;
    private JdbcReporteRepository reporteRepo;
    private JdbcAlertaRepository alertaRepo;
    private AuthService authService;
    private FavoritoService favoritoService;
    private AlertaService alertaService;
    private ReporteService reporteService;
    private VotoService votoService;
    private ReputacionService reputacionService;
    private EventBus eventBus;
    private Local local;
    private Instant ahora;

    @BeforeEach
    void prepararEntornoEnMemoria() throws Exception {
        JdbcDataSource ds = new JdbcDataSource();
        ds.setURL("jdbc:h2:mem:feasthook_it_" + System.nanoTime()
                + ";MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1");
        ds.setUser("sa");
        ds.setPassword("");

        crearEsquema(ds);

        Configuracion config = new Configuracion();
        ahora = Instant.parse("2026-11-28T00:30:00Z"); // sábado 00:30 (noche operativa viernes)
        Clock reloj = Clock.fixed(ahora, ZoneOffset.UTC);

        tm = new TransactionManager(ds);
        usuarioRepo = new JdbcUsuarioRepository(tm);
        localRepo = new JdbcLocalRepository(tm);
        horarioRepo = new JdbcHorarioRepository(tm);
        tramoRepo = new JdbcTramoPrecioRepository(tm);
        var eventoRepo = new JdbcEventoRepository(tm);
        reporteRepo = new JdbcReporteRepository(tm);
        var votoRepo = new JdbcVotoRepository(tm);
        var cambioRepRepo = new JdbcCambioReputacionRepository(tm);
        var favoritoRepo = new JdbcFavoritoRepository(tm);
        alertaRepo = new JdbcAlertaRepository(tm);
        var notifRepo = new JdbcNotificacionRepository(tm);

        SesionActual sesion = new SesionActual();
        eventBus = new EventBus();
        authService = new AuthService(usuarioRepo, sesion, reloj);
        HorarioService horarioService = new HorarioService(horarioRepo, config, ZoneOffset.UTC);
        LocalService localService = new LocalService(localRepo, horarioRepo, tramoRepo, eventoRepo, horarioService);
        GeocercaService geocercaService = new GeocercaService(config);
        ConsensoService consensoService = new ConsensoService(ParametrosConsenso.desde(config));
        reputacionService = new ReputacionService(usuarioRepo, cambioRepRepo, sesion, config, reloj);
        alertaService = new AlertaService(
                alertaRepo, notifRepo, favoritoRepo, localRepo, localService, tm, config, reloj);
        reporteService = new ReporteService(
                reporteRepo, localRepo, usuarioRepo, geocercaService, horarioService, consensoService,
                reputacionService, alertaService, tm, eventBus, config, reloj);
        votoService = new VotoService(
                votoRepo, reporteRepo, localRepo, usuarioRepo, geocercaService, horarioService,
                reporteService, reputacionService, tm, eventBus, config, reloj);
        favoritoService = new FavoritoService(favoritoRepo, localRepo, reloj);

        local = localRepo.guardar(new Local(null, "Sala Hércules", TipoLocal.DISCOTECA,
                new Coordenada(37.3992, -5.9936), "Alameda de Hércules, 42", 450, true, null));
        horarioRepo.guardarOActualizar(new Horario(null, local.getId(), DayOfWeek.FRIDAY,
                LocalTime.of(23, 30), LocalTime.of(6, 0)));
        tramoRepo.guardar(new TramoPrecio(null, local.getId(), DayOfWeek.FRIDAY,
                LocalTime.of(23, 30), LocalTime.of(6, 0), new BigDecimal("10.00"), 1));
    }

    @Test
    void flujoCompletoReporteVotacionReputacionYAlertaLocalVacio() {
        List<EstadoLocalCambiado> eventos = new ArrayList<>();
        eventBus.suscribir(EstadoLocalCambiado.class, eventos::add);

        Usuario u1 = authService.registrar("pablo", "pablo@test.es", "ClaveSegura1");
        Usuario u2 = authService.registrar("lucia", "lucia@test.es", "ClaveSegura2");
        Usuario u3 = authService.registrar("carlos", "carlos@test.es", "ClaveSegura3");
        Usuario u4 = authService.registrar("maria", "maria@test.es", "ClaveSegura4");

        // u1 marca el local como favorito para recibir notificaciones automáticas
        assertTrue(favoritoService.alternar(u1, local.getId()));

        // u1..u4 reportan aforo=1, cola=0 (alcanza F >= 0.70 -> abre alerta LOCAL_VACIO)
        Coordenada enPuerta = local.getUbicacion();
        Reporte r1 = reporteService.emitir(u1, local.getId(), enPuerta, 10.0, new DatosReporte(1, 0, null, null));
        reporteService.emitir(u2, local.getId(), enPuerta, 10.0, new DatosReporte(1, 0, null, null));
        reporteService.emitir(u3, local.getId(), enPuerta, 10.0, new DatosReporte(1, 0, null, null));
        reporteService.emitir(u4, local.getId(), enPuerta, 10.0, new DatosReporte(1, 0, null, null));

        Optional<Alerta> alertaActiva = alertaRepo.buscarActiva(local.getId(), TipoAlerta.LOCAL_VACIO);
        List<Notificacion> notifsU1 = alertaService.listarNotificaciones(u1.getId());

        // u2 y u3 desmienten el reporte de u1 (saldo = -2.0 -> DESCARTADO y castigo -0.15)
        votoService.votar(u2, r1.getId(), enPuerta, 10.0, false);
        votoService.votar(u3, r1.getId(), enPuerta, 10.0, false);

        Reporte r1Actualizado = reporteRepo.buscarPorId(r1.getId()).orElseThrow();
        Usuario u1Actualizado = usuarioRepo.buscarPorId(u1.getId()).orElseThrow();
        List<CambioReputacion> historialU1 = reputacionService.historialDe(u1.getId());
        EstadoLocal estadoFinal = reporteService.calcularEstadoActual(local.getId());

        assertAll(
                () -> assertTrue(alertaActiva.isPresent(), "Debe abrirse alerta LOCAL_VACIO"),
                () -> assertEquals(1, notifsU1.size(), "El usuario con favorito debe recibir notificación"),
                () -> assertEquals(1, alertaService.contarNoLeidas(u1.getId())),
                () -> assertEquals(EstadoReporte.DESCARTADO, r1Actualizado.getEstado()),
                () -> assertEquals(new BigDecimal("0.85"), u1Actualizado.getReputacion().valor()),
                () -> assertEquals(1, historialU1.size()),
                () -> assertEquals(new BigDecimal("-0.15"), historialU1.get(0).getDelta()),
                () -> assertEquals(3, estadoFinal.nReportes()),
                () -> assertEquals(1, estadoFinal.nivelAforo()),
                () -> assertFalse(eventos.isEmpty())
        );
    }

    private static void crearEsquema(JdbcDataSource ds) throws Exception {
        String[] ddls = {
                """
                CREATE TABLE usuario (
                    id BIGINT AUTO_INCREMENT PRIMARY KEY,
                    alias VARCHAR(50) NOT NULL UNIQUE,
                    email VARCHAR(150) NOT NULL UNIQUE,
                    password_hash VARCHAR(100) NOT NULL,
                    rol VARCHAR(20) NOT NULL,
                    reputacion DECIMAL(3,2) NOT NULL,
                    estado_cuenta VARCHAR(20) NOT NULL,
                    motivo_suspension VARCHAR(255),
                    es_simulado BOOLEAN NOT NULL DEFAULT FALSE,
                    perfil_simulado VARCHAR(20),
                    fecha_alta TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
                )
                """,
                """
                CREATE TABLE local (
                    id BIGINT AUTO_INCREMENT PRIMARY KEY,
                    nombre VARCHAR(120) NOT NULL,
                    tipo VARCHAR(20) NOT NULL,
                    latitud DECIMAL(9,6) NOT NULL,
                    longitud DECIMAL(9,6) NOT NULL,
                    direccion VARCHAR(255) NOT NULL,
                    aforo_legal INT NOT NULL,
                    activo BOOLEAN NOT NULL DEFAULT TRUE,
                    promotor_id BIGINT
                )
                """,
                """
                CREATE TABLE horario (
                    id BIGINT AUTO_INCREMENT PRIMARY KEY,
                    local_id BIGINT NOT NULL,
                    dia_semana TINYINT NOT NULL,
                    hora_apertura TIME NOT NULL,
                    hora_cierre TIME NOT NULL,
                    UNIQUE(local_id, dia_semana)
                )
                """,
                """
                CREATE TABLE tramo_precio (
                    id BIGINT AUTO_INCREMENT PRIMARY KEY,
                    local_id BIGINT NOT NULL,
                    dia_semana TINYINT NOT NULL,
                    hora_inicio TIME NOT NULL,
                    hora_fin TIME NOT NULL,
                    precio_entrada DECIMAL(6,2) NOT NULL,
                    consumiciones_incluidas INT NOT NULL DEFAULT 0
                )
                """,
                """
                CREATE TABLE evento_noche (
                    id BIGINT AUTO_INCREMENT PRIMARY KEY,
                    local_id BIGINT NOT NULL,
                    noche_operativa DATE NOT NULL,
                    titulo VARCHAR(150) NOT NULL,
                    descripcion TEXT
                )
                """,
                """
                CREATE TABLE reporte (
                    id BIGINT AUTO_INCREMENT PRIMARY KEY,
                    usuario_id BIGINT NOT NULL,
                    local_id BIGINT NOT NULL,
                    instante TIMESTAMP NOT NULL,
                    noche_operativa DATE NOT NULL,
                    nivel_aforo TINYINT,
                    cola_min INT,
                    precio_entrada DECIMAL(6,2),
                    precio_copa DECIMAL(6,2),
                    distancia_m DOUBLE NOT NULL,
                    estado VARCHAR(20) NOT NULL,
                    simulacion_id BIGINT,
                    es_malicioso BOOLEAN
                )
                """,
                """
                CREATE TABLE voto (
                    id BIGINT AUTO_INCREMENT PRIMARY KEY,
                    reporte_id BIGINT NOT NULL,
                    usuario_id BIGINT NOT NULL,
                    instante TIMESTAMP NOT NULL,
                    confirma BOOLEAN NOT NULL,
                    peso DECIMAL(3,2) NOT NULL,
                    UNIQUE(reporte_id, usuario_id)
                )
                """,
                """
                CREATE TABLE cambio_reputacion (
                    id BIGINT AUTO_INCREMENT PRIMARY KEY,
                    usuario_id BIGINT NOT NULL,
                    reporte_id BIGINT NOT NULL,
                    delta DECIMAL(4,2) NOT NULL,
                    valor_resultante DECIMAL(3,2) NOT NULL,
                    motivo VARCHAR(100) NOT NULL,
                    instante TIMESTAMP NOT NULL
                )
                """,
                """
                CREATE TABLE favorito (
                    usuario_id BIGINT NOT NULL,
                    local_id BIGINT NOT NULL,
                    fecha TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
                    PRIMARY KEY (usuario_id, local_id)
                )
                """,
                """
                CREATE TABLE alerta (
                    id BIGINT AUTO_INCREMENT PRIMARY KEY,
                    local_id BIGINT NOT NULL,
                    tipo VARCHAR(30) NOT NULL,
                    inicio TIMESTAMP NOT NULL,
                    fin TIMESTAMP,
                    valor_detectado VARCHAR(120)
                )
                """,
                """
                CREATE TABLE notificacion (
                    id BIGINT AUTO_INCREMENT PRIMARY KEY,
                    alerta_id BIGINT NOT NULL,
                    usuario_id BIGINT NOT NULL,
                    leida BOOLEAN NOT NULL DEFAULT FALSE,
                    fecha TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
                    UNIQUE(alerta_id, usuario_id)
                )
                """
        };
        try (Connection con = ds.getConnection(); Statement st = con.createStatement()) {
            for (String ddl : ddls) {
                st.execute(ddl);
            }
        }
    }
}
