package com.feasthook.persistencia;

import com.feasthook.modelo.Horario;

import java.time.DayOfWeek;
import java.util.List;
import java.util.Optional;

public interface HorarioRepository {

    List<Horario> listarTodos();

    List<Horario> listarPorLocal(long localId);

    Optional<Horario> buscarPorLocalYDia(long localId, DayOfWeek dia);

    Horario guardarOActualizar(Horario horario);

    void eliminarPorLocalYDia(long localId, DayOfWeek dia);
}
