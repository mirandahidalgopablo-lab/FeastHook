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

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Consultas y filtrado de locales, horarios, tramos de precio y eventos (RF-11, RF-12).
 */
public class LocalService {

    private final LocalRepository localRepository;
    private final HorarioRepository horarioRepository;
    private final TramoPrecioRepository tramoPrecioRepository;
    private final EventoRepository eventoRepository;
    private final HorarioService horarioService;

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
        List<Horario> horarios = horarioRepository.listarPorLocal(local.getId());
        return horarioService.estaAbierto(local, horarios, ahora);
    }

    public Optional<Horario> horarioVigente(long localId, ZonedDateTime ahora) {
        return horarioService.horarioVigente(localId, ahora);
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
