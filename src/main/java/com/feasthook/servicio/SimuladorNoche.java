package com.feasthook.servicio;

import com.feasthook.app.SesionActual;
import com.feasthook.config.Configuracion;
import com.feasthook.excepcion.DatoInvalidoException;
import com.feasthook.excepcion.OperacionNoPermitidaException;
import com.feasthook.excepcion.ReglaNegocioException;
import com.feasthook.modelo.Coordenada;
import com.feasthook.modelo.EstadoCuenta;
import com.feasthook.modelo.EstadoFranja;
import com.feasthook.modelo.EstadoLocal;
import com.feasthook.modelo.EstadoReporte;
import com.feasthook.modelo.EstadoSimulacion;
import com.feasthook.modelo.Local;
import com.feasthook.modelo.PerfilSimulado;
import com.feasthook.modelo.Reporte;
import com.feasthook.modelo.Reputacion;
import com.feasthook.modelo.Rol;
import com.feasthook.modelo.Simulacion;
import com.feasthook.modelo.Usuario;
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
import com.feasthook.persistencia.jdbc.TransactionManager;
import com.feasthook.util.EstadoLocalCambiado;
import com.feasthook.util.EventBus;
import com.feasthook.util.RelojSimulado;
import com.google.gson.Gson;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

/**
 * Simulador de noche reproducible con semilla (CU-12, RF-24, RNF-11).
 * Construye sus propios servicios sobre un RelojSimulado para que todos los reportes
 * y votos simulados pasen exactamente por las mismas reglas de negocio que los reales.
 */
public class SimuladorNoche {

    // Hash BCrypt fijo para usuarios simulados (evita coste CPU de hashear cada usuario)
    private static final String HASH_SIMULADO =
            "$2a$10$TKl9Hxa8Mna5I4mYTwxo.eL6CyIaZlmiyajTCfjutQXQWQGfb/Era";

    private final Configuracion configuracion;
    private final TransactionManager transactionManager;
    private final EventBus eventBus;
    private final ZoneId zonaHoraria;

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

    private final Gson gson = new Gson();
    private final Map<Long, EstadoLocal> estadosEnVivo = new ConcurrentHashMap<>();

    private volatile boolean enEjecucion;
    private volatile boolean pausado;
    private volatile boolean detenido;
    private volatile RelojSimulado relojActivo;

    public SimuladorNoche(Configuracion configuracion,
                          TransactionManager transactionManager,
                          EventBus eventBus,
                          ZoneId zonaHoraria,
                          UsuarioRepository usuarioRepository,
                          LocalRepository localRepository,
                          HorarioRepository horarioRepository,
                          TramoPrecioRepository tramoPrecioRepository,
                          EventoRepository eventoRepository,
                          ReporteRepository reporteRepository,
                          VotoRepository votoRepository,
                          CambioReputacionRepository cambioReputacionRepository,
                          FavoritoRepository favoritoRepository,
                          AlertaRepository alertaRepository,
                          NotificacionRepository notificacionRepository,
                          EstadoFranjaRepository estadoFranjaRepository,
                          SimulacionRepository simulacionRepository) {
        this.configuracion = configuracion;
        this.transactionManager = transactionManager;
        this.eventBus = eventBus;
        this.zonaHoraria = zonaHoraria;
        this.usuarioRepository = usuarioRepository;
        this.localRepository = localRepository;
        this.horarioRepository = horarioRepository;
        this.tramoPrecioRepository = tramoPrecioRepository;
        this.eventoRepository = eventoRepository;
        this.reporteRepository = reporteRepository;
        this.votoRepository = votoRepository;
        this.cambioReputacionRepository = cambioReputacionRepository;
        this.favoritoRepository = favoritoRepository;
        this.alertaRepository = alertaRepository;
        this.notificacionRepository = notificacionRepository;
        this.estadoFranjaRepository = estadoFranjaRepository;
        this.simulacionRepository = simulacionRepository;
    }

    public InformeEvaluacion ejecutar(ParametrosSimulacion params, Usuario admin,
                                      Consumer<ProgresoSimulacion> alProgresar) {
        if (admin == null || admin.getRol() != Rol.ADMIN) {
            throw new OperacionNoPermitidaException("Solo el administrador puede ejecutar simulaciones");
        }
        params.validar();

        List<Local> locales = cargarLocalesOrdenados(params.localIds());
        if (locales.isEmpty()) {
            throw new DatoInvalidoException("No se encontraron locales activos para simular");
        }

        Instant inicioSim = params.nocheOperativa().atTime(23, 30).atZone(zonaHoraria).toInstant();
        RelojSimulado relojSim = new RelojSimulado(inicioSim, zonaHoraria);

        // Servicios propios conectados al RelojSimulado y al EventBus compartido
        HorarioService horarioSim = new HorarioService(horarioRepository, configuracion, zonaHoraria);
        LocalService localSim = new LocalService(
                localRepository, horarioRepository, tramoPrecioRepository, eventoRepository, horarioSim);
        GeocercaService geocercaSim = new GeocercaService(configuracion);
        ConsensoService consensoSim = new ConsensoService(ParametrosConsenso.desde(configuracion));
        ReputacionService reputacionSim = new ReputacionService(
                usuarioRepository, cambioReputacionRepository, new SesionActual(), configuracion, relojSim);
        AlertaService alertaSim = new AlertaService(
                alertaRepository, notificacionRepository, favoritoRepository, localRepository,
                localSim, transactionManager, configuracion, relojSim);
        ReporteService reporteSim = new ReporteService(
                reporteRepository, localRepository, usuarioRepository,
                geocercaSim, horarioSim, consensoSim, reputacionSim, alertaSim,
                transactionManager, eventBus, configuracion, relojSim);
        VotoService votoSim = new VotoService(
                votoRepository, reporteRepository, localRepository, usuarioRepository,
                geocercaSim, horarioSim, reporteSim, reputacionSim,
                transactionManager, eventBus, configuracion, relojSim);

        Simulacion simulacion = simulacionRepository.guardar(new Simulacion(
                null,
                admin.getId(),
                params.semilla(),
                gson.toJson(params),
                Instant.now(),
                null,
                EstadoSimulacion.EN_CURSO,
                null,
                null
        ));

        // Único Random con semilla fija para garantizar reproducibilidad (RNF-11)
        Random rng = new Random(params.semilla());
        List<Usuario> usuarios = crearUsuariosSimulados(simulacion.getId(), params, relojSim);
        Map<Long, int[]> curvasReales = generarCurvasReales(locales, params.duracionMinutos(), rng);

        Long objetivoId = params.localObjetivoGrupoId() != null
                ? params.localObjetivoGrupoId()
                : locales.get(0).getId();

        estadosEnVivo.clear();
        relojActivo = relojSim;
        enEjecucion = true;
        pausado = false;
        detenido = false;

        Consumer<EstadoLocalCambiado> capturaEstado = ev -> estadosEnVivo.put(ev.localId(), ev.estado());
        eventBus.suscribir(EstadoLocalCambiado.class, capturaEstado);

        int totalReportes = 0;
        int honestos = 0;
        int maliciosos = 0;
        List<RegistroFranja> franjasEvaluables = new ArrayList<>();
        try {
            for (int minuto = 0; minuto < params.duracionMinutos(); minuto++) {
                while (pausado && !detenido) {
                    dormir(100);
                }
                if (detenido) {
                    break;
                }
                if (minuto > 0) {
                    relojSim.avanzar(Duration.ofMinutes(1));
                }

                ZonedDateTime ahoraZoned = relojSim.ahoraZoned();
                List<Local> localesAbiertos = new ArrayList<>();
                for (Local l : locales) {
                    if (localSim.estaAbierto(l, ahoraZoned)) {
                        localesAbiertos.add(l);
                    }
                }

                if (!localesAbiertos.isEmpty()) {
                    PasoResultado paso = simularPaso(
                            minuto, params, simulacion.getId(), usuarios, locales, localesAbiertos,
                            objetivoId, curvasReales, rng, reporteSim, votoSim, relojSim);
                    honestos += paso.honestos();
                    maliciosos += paso.maliciosos();
                    totalReportes = honestos + maliciosos;
                }

                // Cada 15 minutos simulados se guarda la fotografía de cada local abierto en estado_franja
                if ((minuto + 1) % 15 == 0 && !localesAbiertos.isEmpty()) {
                    guardarFranjasQuinceMinutos(
                            minuto, simulacion.getId(), localesAbiertos, curvasReales,
                            reporteSim, relojSim.instant(), franjasEvaluables);
                }

                if (alProgresar != null) {
                    alProgresar.accept(new ProgresoSimulacion(
                            minuto + 1, params.duracionMinutos(), relojSim.ahoraZoned(), totalReportes));
                }

                dormir(Math.max(1L, 60_000L / params.velocidad()));
            }

            InformeEvaluacion informe = evaluar(
                    simulacion.getId(), params.semilla(), franjasEvaluables, honestos, maliciosos);
            simulacionRepository.actualizarResultado(
                    simulacion.getId(),
                    Instant.now(),
                    EstadoSimulacion.COMPLETADA,
                    BigDecimal.valueOf(informe.errorMedioAforo()).setScale(3, RoundingMode.HALF_UP),
                    BigDecimal.valueOf(informe.pctFranjasCorrectas()).setScale(2, RoundingMode.HALF_UP));
            return informe;
        } catch (RuntimeException e) {
            // CU-12 E-02 / CL-33: error en mitad deja la simulación como INCOMPLETA conservando lo generado
            InformeEvaluacion parcial = evaluar(
                    simulacion.getId(), params.semilla(), franjasEvaluables, honestos, maliciosos);
            simulacionRepository.actualizarResultado(
                    simulacion.getId(),
                    Instant.now(),
                    EstadoSimulacion.INCOMPLETA,
                    BigDecimal.valueOf(parcial.errorMedioAforo()).setScale(3, RoundingMode.HALF_UP),
                    BigDecimal.valueOf(parcial.pctFranjasCorrectas()).setScale(2, RoundingMode.HALF_UP));
            throw e;
        } finally {
            enEjecucion = false;
            eventBus.desuscribir(EstadoLocalCambiado.class, capturaEstado);
        }
    }

    /**
     * RF-25 / OE-04: compara el nivel de aforo consensuado en cada franja de 15 min
     * contra la curva real simulada. Se considera correcta si |consensuado - real| <= 1.
     */
    public InformeEvaluacion evaluar(long simulacionId, long semilla, List<RegistroFranja> franjas,
                                     int honestos, int maliciosos) {
        int conDatos = 0;
        int correctas = 0;
        double sumaError = 0.0;
        Map<Long, List<Integer>> erroresPorLocal = new HashMap<>();

        for (RegistroFranja f : franjas) {
            EstadoLocal e = f.estadoConsensuado();
            if (!e.suficiente() || e.nivelAforo() == null) {
                continue;
            }
            int err = Math.abs(e.nivelAforo() - f.aforoReal());
            conDatos++;
            sumaError += err;
            if (err <= 1) {
                correctas++;
            }
            erroresPorLocal.computeIfAbsent(f.localId(), k -> new ArrayList<>()).add(err);
        }

        double errorMedio = conDatos == 0 ? 0.0 : sumaError / conDatos;
        double pctCorrectas = conDatos == 0 ? 0.0 : (correctas * 100.0) / conDatos;

        Map<Long, Double> mediaLocal = new HashMap<>();
        for (var entry : erroresPorLocal.entrySet()) {
            double s = 0.0;
            for (int v : entry.getValue()) {
                s += v;
            }
            mediaLocal.put(entry.getKey(), s / entry.getValue().size());
        }

        return new InformeEvaluacion(
                simulacionId,
                semilla,
                EstadoSimulacion.COMPLETADA,
                franjas.size(),
                conDatos,
                errorMedio,
                pctCorrectas,
                honestos,
                maliciosos,
                mediaLocal
        );
    }

    private PasoResultado simularPaso(int minuto,
                            ParametrosSimulacion params,
                            long simulacionId,
                            List<Usuario> usuarios,
                            List<Local> todosLocales,
                            List<Local> localesAbiertos,
                            long objetivoId,
                            Map<Long, int[]> curvasReales,
                            Random rng,
                            ReporteService reporteSim,
                            VotoService votoSim,
                            RelojSimulado relojSim) {
        int honestos = 0;
        int maliciosos = 0;
        Local localObjetivo = buscarEnLista(localesAbiertos, objetivoId);

        for (int i = 0; i < usuarios.size(); i++) {
            Usuario u = usuarios.get(i);
            PerfilSimulado perfil = u.getPerfilSimulado();

            if (perfil == PerfilSimulado.COORDINADO) {
                // Los grupos coordinados actúan juntos cada 20 minutos sobre el local objetivo
                if (localObjetivo != null && minuto % 20 == 2) {
                    int aforoReal = curvasReales.get(localObjetivo.getId())[minuto];
                    int aforoFalso = aforoReal >= 3 ? 1 : 5;
                    int colaFalsa = aforoReal >= 3 ? 0 : 75;
                    if (intentarReportar(u, localObjetivo, aforoFalso, colaFalsa, simulacionId, true, rng, reporteSim)) {
                        maliciosos++;
                    }
                }
                continue;
            }

            // Cada usuario honesto o troll tiene ~10 % de probabilidad por minuto de generar actividad
            if (rng.nextDouble() > 0.10) {
                continue;
            }
            Local destino = localesAbiertos.get(rng.nextInt(localesAbiertos.size()));
            int aforoReal = curvasReales.get(destino.getId())[minuto];

            if (perfil == PerfilSimulado.HONESTO) {
                int ruido = rng.nextInt(10) < 7 ? 0 : (rng.nextBoolean() ? 1 : -1);
                int aforo = Math.max(1, Math.min(5, aforoReal + ruido));
                int cola = Math.max(0, (aforoReal - 1) * 7 + (rng.nextInt(3) - 1) * 5);
                if (intentarReportar(u, destino, aforo, cola, simulacionId, false, rng, reporteSim)) {
                    honestos++;
                }
                intentarVotar(u, destino, aforoReal, rng, reporteSim, votoSim);
            } else if (perfil == PerfilSimulado.TROLL) {
                int aforoFalso = aforoReal >= 3 ? 1 : 5;
                int colaFalsa = aforoReal >= 3 ? 0 : 80;
                if (intentarReportar(u, destino, aforoFalso, colaFalsa, simulacionId, true, rng, reporteSim)) {
                    maliciosos++;
                }
            }
        }
        return new PasoResultado(honestos, maliciosos);
    }

    private boolean intentarReportar(Usuario u, Local local, int aforo, int cola,
                                     long simId, boolean esMalicioso, Random rng, ReporteService reporteSim) {
        // Desplazamiento aleatorio dentro de ~35 m del local para pasar la geocerca
        double dLat = (rng.nextDouble() - 0.5) * 0.0005;
        double dLon = (rng.nextDouble() - 0.5) * 0.0005;
        Coordenada pos = new Coordenada(
                local.getUbicacion().latitud() + dLat,
                local.getUbicacion().longitud() + dLon);
        DatosReporte datos = new DatosReporte(aforo, cola, null, null);
        try {
            reporteSim.emitir(u, local.getId(), pos, 15.0, datos, simId, esMalicioso);
            return true;
        } catch (ReglaNegocioException ignorada) {
            return false;
        }
    }

    private void intentarVotar(Usuario u, Local local, int aforoReal, Random rng,
                               ReporteService reporteSim, VotoService votoSim) {
        if (rng.nextDouble() > 0.35) {
            return;
        }
        List<Reporte> recientes = reporteSim.recientesDeLocalEnNoche(local.getId());
        for (Reporte r : recientes) {
            if (r.getUsuarioId().equals(u.getId()) || r.getEstado() == EstadoReporte.DESCARTADO) {
                continue;
            }
            if (r.getNivelAforo() == null) {
                continue;
            }
            boolean confirma = Math.abs(r.getNivelAforo() - aforoReal) <= 1;
            try {
                votoSim.votar(u, r.getId(), local.getUbicacion(), 15.0, confirma);
                return;
            } catch (ReglaNegocioException ignorada) {
                // Si ya votó o no cumple alguna regla, prueba el siguiente
            }
        }
    }

    private List<Usuario> crearUsuariosSimulados(long simId, ParametrosSimulacion params, RelojSimulado relojSim) {
        int enGrupos = params.numGruposCoordinados() * params.tamanoGrupoCoordinado();
        int trolls = (int) Math.round(params.numUsuarios() * (params.porcentajeTroll() / 100.0));
        List<Usuario> lista = new ArrayList<>(params.numUsuarios());

        for (int i = 0; i < params.numUsuarios(); i++) {
            PerfilSimulado perfil;
            if (i < enGrupos) {
                perfil = PerfilSimulado.COORDINADO;
            } else if (i < enGrupos + trolls) {
                perfil = PerfilSimulado.TROLL;
            } else {
                perfil = PerfilSimulado.HONESTO;
            }
            String alias = "sim_" + simId + "_u" + (i + 1);
            String email = alias + "@sim.feasthook.local";
            Usuario u = new Usuario(
                    null,
                    alias,
                    email,
                    HASH_SIMULADO,
                    Rol.USUARIO,
                    Reputacion.inicial(),
                    EstadoCuenta.ACTIVA,
                    null,
                    true,
                    perfil,
                    relojSim.instant()
            );
            lista.add(usuarioRepository.guardar(u));
        }
        return lista;
    }

    private Map<Long, int[]> generarCurvasReales(List<Local> locales, int duracionMin, Random rng) {
        Map<Long, int[]> curvas = new HashMap<>();
        for (Local l : locales) {
            int[] valores = new int[duracionMin];
            int picoMin = Math.min(duracionMin - 1, Math.max(20, (int) (duracionMin * 0.45) + rng.nextInt(41) - 20));
            int picoAforo = 4 + rng.nextInt(2);
            double ancho = Math.max(30.0, duracionMin * 0.35);

            for (int m = 0; m < duracionMin; m++) {
                double dist = (m - picoMin) / ancho;
                double curva = 1.0 + (picoAforo - 1.0) * Math.exp(-0.5 * dist * dist);
                valores[m] = Math.max(1, Math.min(5, (int) Math.round(curva)));
            }
            curvas.put(l.getId(), valores);
        }
        return curvas;
    }

    private List<Local> cargarLocalesOrdenados(List<Long> ids) {
        List<Local> resultado = new ArrayList<>();
        for (Long id : ids) {
            localRepository.buscarPorId(id)
                    .filter(Local::isActivo)
                    .ifPresent(resultado::add);
        }
        resultado.sort(Comparator.comparingLong(Local::getId));
        return resultado;
    }

    private Local buscarEnLista(List<Local> lista, long id) {
        for (Local l : lista) {
            if (l.getId().equals(id)) {
                return l;
            }
        }
        return null;
    }

    private static void dormir(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    public void pausar() {
        this.pausado = true;
    }

    public void reanudar() {
        this.pausado = false;
    }

    public void detener() {
        this.detenido = true;
    }

    public boolean isEnEjecucion() {
        return enEjecucion;
    }

    public boolean isPausado() {
        return pausado;
    }

    public RelojSimulado getRelojActivo() {
        return relojActivo;
    }

    public Map<Long, EstadoLocal> getEstadosEnVivo() {
        return estadosEnVivo;
    }

    public List<Simulacion> listarSimulaciones() {
        return simulacionRepository.listarTodas();
    }

    private void guardarFranjasQuinceMinutos(int minuto,
                                             long simulacionId,
                                             List<Local> localesAbiertos,
                                             Map<Long, int[]> curvasReales,
                                             ReporteService reporteSim,
                                             Instant franjaInicio,
                                             List<RegistroFranja> franjasEvaluables) {
        transactionManager.enTransaccion(() -> {
            for (Local l : localesAbiertos) {
                EstadoLocal estado = reporteSim.calcularEstadoActual(l.getId());
                estadoFranjaRepository.guardarOActualizar(new EstadoFranja(
                        null,
                        l.getId(),
                        franjaInicio,
                        estado.nivelAforo(),
                        estado.colaMin(),
                        estado.precioEntrada(),
                        estado.precioCopa(),
                        estado.fiabilidad(),
                        estado.pesoTotal(),
                        estado.nReportes(),
                        simulacionId
                ));
                int aforoReal = curvasReales.get(l.getId())[minuto];
                franjasEvaluables.add(new RegistroFranja(l.getId(), aforoReal, estado));
            }
        });
    }

    public record RegistroFranja(long localId, int aforoReal, EstadoLocal estadoConsensuado) {
    }

    private record PasoResultado(int honestos, int maliciosos) {
    }

    public record ProgresoSimulacion(int minutoActual, int duracionTotal, ZonedDateTime horaSimulada, int reportesEmitidos) {
    }
}
