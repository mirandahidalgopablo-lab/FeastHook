package com.feasthook.servicio;

import com.feasthook.config.Configuracion;
import com.feasthook.modelo.Horario;
import com.feasthook.modelo.Local;
import com.feasthook.persistencia.HorarioRepository;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.List;
import java.util.Optional;
import java.util.function.BooleanSupplier;

/**
 * Calcula la noche operativa y determina si un local está abierto,
 * teniendo en cuenta horarios que cruzan la medianoche (RN-05.1).
 */
public class HorarioService {

    private final HorarioRepository horarioRepository;
    private final LocalTime inicioNoche;
    private final LocalTime finNoche;
    private final ZoneId zonaHoraria;
    private BooleanSupplier modoPrueba = () -> false;

    public HorarioService(HorarioRepository horarioRepository, Configuracion config, ZoneId zonaHoraria) {
        this.horarioRepository = horarioRepository;
        this.inicioNoche = LocalTime.parse(config.texto("noche.inicio"));
        this.finNoche = LocalTime.parse(config.texto("noche.fin"));
        this.zonaHoraria = zonaHoraria;
    }

    public void setModoPrueba(BooleanSupplier modoPrueba) {
        this.modoPrueba = modoPrueba != null ? modoPrueba : () -> false;
    }

    /**
     * RN-05.1: una noche operativa abarca desde noche.inicio (18:00) del día D
     * hasta noche.fin (07:59) del día D+1.
     */
    public LocalDate nocheOperativa(LocalDateTime fechaHora) {
        LocalTime hora = fechaHora.toLocalTime();
        if (!hora.isAfter(finNoche)) {
            return fechaHora.toLocalDate().minusDays(1);
        }
        return fechaHora.toLocalDate();
    }

    public LocalDate nocheOperativa(Instant instante) {
        return nocheOperativa(LocalDateTime.ofInstant(instante, zonaHoraria));
    }

    public LocalTime getInicioNoche() {
        return inicioNoche;
    }

    public LocalTime getFinNoche() {
        return finNoche;
    }

    public boolean estaAbierto(Local local, ZonedDateTime ahora) {
        if (local == null || !local.isActivo()) {
            return false;
        }
        if (modoPrueba.getAsBoolean()) {
            return true;
        }
        Optional<Horario> horario = horarioVigente(local.getId(), ahora);
        return horario.map(h -> h.contiene(ahora.toLocalTime())).orElse(false);
    }

    public boolean estaAbierto(Local local, List<Horario> horarios, ZonedDateTime ahora) {
        if (local == null || !local.isActivo()) {
            return false;
        }
        if (modoPrueba.getAsBoolean()) {
            return true;
        }
        if (horarios == null) {
            return false;
        }
        DayOfWeek diaNoche = nocheOperativa(ahora.toLocalDateTime()).getDayOfWeek();
        LocalTime horaActual = ahora.toLocalTime();
        for (Horario h : horarios) {
            if (h.getDia() == diaNoche && h.contiene(horaActual)) {
                return true;
            }
        }
        return false;
    }

    public Optional<Horario> horarioVigente(long localId, ZonedDateTime ahora) {
        DayOfWeek diaNoche = nocheOperativa(ahora.toLocalDateTime()).getDayOfWeek();
        return horarioRepository.buscarPorLocalYDia(localId, diaNoche);
    }
}
