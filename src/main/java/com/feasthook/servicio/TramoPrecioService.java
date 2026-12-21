package com.feasthook.servicio;

import com.feasthook.excepcion.DatoInvalidoException;
import com.feasthook.excepcion.OperacionNoPermitidaException;
import com.feasthook.excepcion.SolapeTramoException;
import com.feasthook.modelo.Horario;
import com.feasthook.modelo.Local;
import com.feasthook.modelo.Rol;
import com.feasthook.modelo.TramoPrecio;
import com.feasthook.modelo.Usuario;
import com.feasthook.persistencia.HorarioRepository;
import com.feasthook.persistencia.LocalRepository;
import com.feasthook.persistencia.TramoPrecioRepository;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Gestión de tramos de precio oficiales sin solapes y con comprobación
 * de cobertura completa del horario de apertura (RN-05.2, RF-08, CL-05, CL-10, CL-18).
 */
public class TramoPrecioService {

    private static final DateTimeFormatter HORA_FMT = DateTimeFormatter.ofPattern("HH:mm");

    private final LocalRepository localRepository;
    private final HorarioRepository horarioRepository;
    private final TramoPrecioRepository tramoPrecioRepository;

    public TramoPrecioService(LocalRepository localRepository,
                              HorarioRepository horarioRepository,
                              TramoPrecioRepository tramoPrecioRepository) {
        this.localRepository = localRepository;
        this.horarioRepository = horarioRepository;
        this.tramoPrecioRepository = tramoPrecioRepository;
    }

    public TramoPrecio guardar(Usuario promotor, TramoPrecio nuevo) {
        Local local = verificarPromotorDelLocal(promotor, nuevo.getLocalId());

        if (nuevo.getPrecioEntrada() == null || nuevo.getPrecioEntrada().compareTo(BigDecimal.ZERO) < 0) {
            throw new DatoInvalidoException("El precio de entrada debe ser mayor o igual que 0");
        }
        if (nuevo.getConsumicionesIncluidas() < 0) {
            throw new DatoInvalidoException("Las consumiciones incluidas no pueden ser negativas");
        }
        // CL-05: hora de fin igual a la de inicio se rechaza
        if (nuevo.getInicio().equals(nuevo.getFin())) {
            throw new DatoInvalidoException("La hora de inicio y fin del tramo no pueden ser iguales");
        }

        Horario horario = horarioRepository.buscarPorLocalYDia(local.getId(), nuevo.getDia())
                .orElseThrow(() -> new DatoInvalidoException(
                        "Primero define el horario de apertura del " + nombreDia(nuevo.getDia())));

        int iniNuevo = minutosDesdeApertura(nuevo.getInicio(), horario.getApertura());
        int finNuevo = minutosDesdeAperturaFin(nuevo.getFin(), horario.getApertura());
        int finHorario = minutosDesdeAperturaFin(horario.getCierre(), horario.getApertura());

        if (finNuevo <= iniNuevo || finNuevo > finHorario) {
            throw new DatoInvalidoException("El tramo debe estar dentro del horario del local ("
                    + horario.getApertura().format(HORA_FMT) + "–" + horario.getCierre().format(HORA_FMT) + ")");
        }

        // RN-05.2 / CL-10: comprobar solapes con los demás tramos de ese día
        List<TramoPrecio> existentes = tramoPrecioRepository.listarPorLocalYDia(local.getId(), nuevo.getDia());
        for (TramoPrecio otro : existentes) {
            if (nuevo.getId() != null && nuevo.getId().equals(otro.getId())) {
                continue;
            }
            int iniOtro = minutosDesdeApertura(otro.getInicio(), horario.getApertura());
            int finOtro = minutosDesdeAperturaFin(otro.getFin(), horario.getApertura());
            if (iniNuevo < finOtro && iniOtro < finNuevo) {
                throw new SolapeTramoException("El tramo se solapa con el tramo existente "
                        + otro.getInicio().format(HORA_FMT) + "–" + otro.getFin().format(HORA_FMT));
            }
        }

        return tramoPrecioRepository.guardar(nuevo);
    }

    public void eliminar(Usuario promotor, long localId, long tramoId) {
        verificarPromotorDelLocal(promotor, localId);
        boolean perteneceAlLocal = tramoPrecioRepository.listarPorLocal(localId).stream()
                .anyMatch(t -> t.getId() != null && t.getId().equals(tramoId));
        if (!perteneceAlLocal) {
            throw new OperacionNoPermitidaException("El tramo indicado no pertenece a este local");
        }
        tramoPrecioRepository.eliminar(tramoId);
    }

    public List<TramoPrecio> listarPorLocal(long localId) {
        return tramoPrecioRepository.listarPorLocal(localId);
    }

    /**
     * Devuelve la lista de huecos sin cubrir en el horario de ese día (vacía si cubre el 100 %).
     */
    public List<String> detectarHuecos(long localId, DayOfWeek dia) {
        var horarioOpt = horarioRepository.buscarPorLocalYDia(localId, dia);
        if (horarioOpt.isEmpty()) {
            return List.of();
        }
        Horario h = horarioOpt.get();
        int finHorario = minutosDesdeAperturaFin(h.getCierre(), h.getApertura());

        List<TramoPrecio> tramos = new ArrayList<>(tramoPrecioRepository.listarPorLocalYDia(localId, dia));
        tramos.sort(Comparator.comparingInt(t -> minutosDesdeApertura(t.getInicio(), h.getApertura())));

        List<String> huecos = new ArrayList<>();
        int cursor = 0;
        for (TramoPrecio t : tramos) {
            int ini = minutosDesdeApertura(t.getInicio(), h.getApertura());
            int fin = minutosDesdeAperturaFin(t.getFin(), h.getApertura());
            if (ini > cursor) {
                huecos.add(formatearDesdeApertura(h.getApertura(), cursor) + "–"
                        + formatearDesdeApertura(h.getApertura(), ini));
            }
            cursor = Math.max(cursor, fin);
        }
        if (cursor < finHorario) {
            huecos.add(formatearDesdeApertura(h.getApertura(), cursor) + "–" + h.getCierre().format(HORA_FMT));
        }
        return huecos;
    }

    public void validarCobertura(long localId, DayOfWeek dia) {
        List<String> huecos = detectarHuecos(localId, dia);
        if (!huecos.isEmpty()) {
            throw new DatoInvalidoException("Falta cubrir el horario completo. Huecos: " + String.join(", ", huecos));
        }
    }

    protected Local verificarPromotorDelLocal(Usuario promotor, long localId) {
        if (promotor == null || promotor.getRol() != Rol.PROMOTOR) {
            throw new OperacionNoPermitidaException("Solo un promotor puede modificar precios oficiales");
        }
        Local local = localRepository.buscarPorId(localId)
                .orElseThrow(() -> new DatoInvalidoException("Local no encontrado"));
        // CL-18: solo el promotor asignado al local puede editarlo
        if (local.getPromotorId() == null || !local.getPromotorId().equals(promotor.getId())) {
            throw new OperacionNoPermitidaException("No eres el promotor asignado a este local");
        }
        return local;
    }

    private static int minutosDesdeApertura(LocalTime hora, LocalTime apertura) {
        int mHora = hora.getHour() * 60 + hora.getMinute();
        int mApertura = apertura.getHour() * 60 + apertura.getMinute();
        return (mHora - mApertura + 1440) % 1440;
    }

    private static int minutosDesdeAperturaFin(LocalTime fin, LocalTime apertura) {
        int m = minutosDesdeApertura(fin, apertura);
        return m == 0 ? 1440 : m;
    }

    private static String formatearDesdeApertura(LocalTime apertura, int offsetMin) {
        return apertura.plusMinutes(offsetMin).format(HORA_FMT);
    }

    private static String nombreDia(DayOfWeek dia) {
        return switch (dia) {
            case MONDAY -> "lunes";
            case TUESDAY -> "martes";
            case WEDNESDAY -> "miércoles";
            case THURSDAY -> "jueves";
            case FRIDAY -> "viernes";
            case SATURDAY -> "sábado";
            case SUNDAY -> "domingo";
        };
    }
}
