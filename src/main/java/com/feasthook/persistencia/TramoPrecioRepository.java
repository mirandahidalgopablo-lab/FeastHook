package com.feasthook.persistencia;

import com.feasthook.modelo.TramoPrecio;

import java.time.DayOfWeek;
import java.util.List;

public interface TramoPrecioRepository {

    List<TramoPrecio> listarPorLocal(long localId);

    List<TramoPrecio> listarPorLocalYDia(long localId, DayOfWeek dia);

    TramoPrecio guardar(TramoPrecio tramo);

    void eliminar(long tramoId);
}
