package com.feasthook.servicio;

import com.feasthook.excepcion.DatoInvalidoException;
import com.feasthook.modelo.EventoNoche;
import com.feasthook.modelo.Horario;
import com.feasthook.modelo.Local;
import com.feasthook.modelo.Usuario;
import com.feasthook.persistencia.EventoRepository;
import com.feasthook.persistencia.HorarioRepository;
import com.feasthook.persistencia.LocalRepository;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.function.Consumer;

/**
 * Operaciones del promotor asignado a un local: horarios semanales y eventos (RF-07, RF-09, CL-18).
 */
public class PromotorService {

    private final LocalRepository localRepository;
    private final HorarioRepository horarioRepository;
    private final EventoRepository eventoRepository;
    private final TramoPrecioService tramoPrecioService;
    private Consumer<Long> alModificarHorario;

    public PromotorService(LocalRepository localRepository,
                           HorarioRepository horarioRepository,
                           EventoRepository eventoRepository,
                           TramoPrecioService tramoPrecioService) {
        this.localRepository = localRepository;
        this.horarioRepository = horarioRepository;
        this.eventoRepository = eventoRepository;
        this.tramoPrecioService = tramoPrecioService;
    }

    public void alModificarHorario(Consumer<Long> alModificarHorario) {
        this.alModificarHorario = alModificarHorario;
    }

    public List<Local> localesDePromotor(long promotorId) {
        return localRepository.listarPorPromotor(promotorId);
    }

    public List<Horario> horariosDeLocal(long localId) {
        return horarioRepository.listarPorLocal(localId);
    }

    public Horario guardarHorario(Usuario promotor, long localId, DayOfWeek dia,
                                  LocalTime apertura, LocalTime cierre) {
        tramoPrecioService.verificarPromotorDelLocal(promotor, localId);
        if (dia == null || apertura == null || cierre == null) {
            throw new DatoInvalidoException("Indica día, hora de apertura y hora de cierre");
        }
        if (apertura.equals(cierre)) {
            throw new DatoInvalidoException("La hora de apertura y cierre no pueden coincidir");
        }
        Horario guardado = horarioRepository.guardarOActualizar(new Horario(null, localId, dia, apertura, cierre));
        if (alModificarHorario != null) {
            alModificarHorario.accept(localId);
        }
        return guardado;
    }

    public void eliminarHorario(Usuario promotor, long localId, DayOfWeek dia) {
        tramoPrecioService.verificarPromotorDelLocal(promotor, localId);
        horarioRepository.eliminarPorLocalYDia(localId, dia);
        if (alModificarHorario != null) {
            alModificarHorario.accept(localId);
        }
    }

    public List<EventoNoche> eventosDeLocal(long localId) {
        return eventoRepository.listarPorLocal(localId);
    }

    public EventoNoche publicarEvento(Usuario promotor, long localId, LocalDate nocheOperativa,
                                      String titulo, String descripcion) {
        tramoPrecioService.verificarPromotorDelLocal(promotor, localId);
        if (nocheOperativa == null) {
            throw new DatoInvalidoException("Selecciona la fecha de la noche operativa");
        }
        String tituloLimpio = titulo == null ? "" : titulo.trim();
        if (tituloLimpio.isEmpty()) {
            throw new DatoInvalidoException("El título del evento es obligatorio");
        }
        String descLimpia = descripcion == null || descripcion.isBlank() ? null : descripcion.trim();
        return eventoRepository.guardar(new EventoNoche(null, localId, nocheOperativa, tituloLimpio, descLimpia));
    }

    public void eliminarEvento(Usuario promotor, long localId, long eventoId) {
        tramoPrecioService.verificarPromotorDelLocal(promotor, localId);
        eventoRepository.eliminar(eventoId);
    }
}
