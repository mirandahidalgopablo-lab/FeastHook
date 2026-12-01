package com.feasthook.servicio;

import com.feasthook.modelo.EventoNoche;
import com.feasthook.modelo.Horario;
import com.feasthook.modelo.Local;
import com.feasthook.modelo.TipoLocal;
import com.feasthook.modelo.TramoPrecio;
import com.feasthook.persistencia.EventoRepository;
import com.feasthook.persistencia.HorarioRepository;
import com.feasthook.persistencia.LocalRepository;
import com.feasthook.persistencia.TramoPrecioRepository;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Consultas y filtrado de locales, horarios, tramos de precio y eventos (RF-11, RF-12).
 */
public class LocalService {

    private final LocalRepository localRepository;
    private final HorarioRepository horarioRepository;
    private final TramoPrecioRepository tramoPrecioRepository;
    private final EventoRepository eventoRepository;
    private final HorarioService horarioService;
    private final Map<Long, List<Horario>> horariosCache = new ConcurrentHashMap<>();
    private volatile boolean cacheHorariosCargada;

    public LocalService(LocalRepository localRepository,
                        HorarioRepository horarioRepository,
                        TramoPrecioRepository tramoPrecioRepository,
                        EventoRepository eventoRepository,
                        HorarioService horarioService) {
        this.localRepository = localRepository;
        this.horarioRepository = horarioRepository;
        this.tramoPrecioRepository = tramoPrecioRepository;
        this.eventoRepository = eventoRepository;
        this.horarioService = horarioService;
    }

    public List<Local> listarActivos() {
        return localRepository.listarActivos();
    }

    public Optional<Local> buscarPorId(long id) {
        return localRepository.buscarPorId(id);
    }

    public List<Local> filtrar(TipoLocal tipo, boolean soloAbiertos, ZonedDateTime ahora) {
        List<Local> activos = localRepository.listarActivos();
        List<Local> resultado = new ArrayList<>();
        for (Local local : activos) {
            if (tipo != null && local.getTipo() != tipo) {
                continue;
            }
            if (soloAbiertos && !estaAbierto(local, ahora)) {
                continue;
            }
            resultado.add(local);
        }
        return resultado;
    }

    public boolean estaAbierto(Local local, ZonedDateTime ahora) {
        if (local == null || local.getId() == null) {
            return false;
        }
        cargarHorariosSiFalta();
        List<Horario> horarios = horariosCache.getOrDefault(local.getId(), List.of());
        return horarioService.estaAbierto(local, horarios, ahora);
    }

    public Optional<Horario> horarioVigente(long localId, ZonedDateTime ahora) {
        cargarHorariosSiFalta();
        DayOfWeek diaNoche = horarioService.nocheOperativa(ahora.toLocalDateTime()).getDayOfWeek();
        for (Horario h : horariosCache.getOrDefault(localId, List.of())) {
            if (h.getDia() == diaNoche) {
                return Optional.of(h);
            }
        }
        return Optional.empty();
    }

    public synchronized void invalidarHorarios(long localId) {
        if (!cacheHorariosCargada) {
            return;
        }
        List<Horario> actualizados = horarioRepository.listarPorLocal(localId);
        if (actualizados == null || actualizados.isEmpty()) {
            horariosCache.remove(localId);
        } else {
            horariosCache.put(localId, List.copyOf(actualizados));
        }
    }

    private void cargarHorariosSiFalta() {
        if (cacheHorariosCargada) {
            return;
        }
        synchronized (this) {
            if (cacheHorariosCargada) {
                return;
            }
            List<Horario> todos = horarioRepository.listarTodos();
            Map<Long, List<Horario>> agrupados = new HashMap<>();
            if (todos != null) {
                for (Horario h : todos) {
                    agrupados.computeIfAbsent(h.getLocalId(), k -> new ArrayList<>()).add(h);
                }
            }
            horariosCache.clear();
            agrupados.forEach((id, lista) -> horariosCache.put(id, List.copyOf(lista)));
            cacheHorariosCargada = true;
        }
    }

    public Optional<TramoPrecio> tramoVigente(long localId, ZonedDateTime ahora) {
        LocalDate noche = horarioService.nocheOperativa(ahora.toLocalDateTime());
        List<TramoPrecio> tramos = tramoPrecioRepository.listarPorLocalYDia(localId, noche.getDayOfWeek());
        LocalTime horaActual = ahora.toLocalTime();
        for (TramoPrecio tramo : tramos) {
            if (tramo.contiene(horaActual)) {
                return Optional.of(tramo);
            }
        }
        return Optional.empty();
    }

    public List<EventoNoche> eventosDeLaNoche(long localId, ZonedDateTime ahora) {
        LocalDate noche = horarioService.nocheOperativa(ahora.toLocalDateTime());
        return eventoRepository.listarPorLocalYFecha(localId, noche);
    }
}
