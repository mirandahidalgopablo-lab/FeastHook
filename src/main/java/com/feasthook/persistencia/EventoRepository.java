package com.feasthook.persistencia;

import com.feasthook.modelo.EventoNoche;

import java.time.LocalDate;
import java.util.List;

public interface EventoRepository {

    List<EventoNoche> listarPorLocalYFecha(long localId, LocalDate nocheOperativa);

    List<EventoNoche> listarPorLocal(long localId);

    EventoNoche guardar(EventoNoche evento);

    void eliminar(long eventoId);
}
