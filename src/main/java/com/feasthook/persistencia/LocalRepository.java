package com.feasthook.persistencia;

import com.feasthook.modelo.Local;

import java.util.List;
import java.util.Optional;

public interface LocalRepository extends Repository<Local, Long> {

    List<Local> listarActivos();

    List<Local> listarTodos();

    List<Local> listarPorPromotor(long promotorId);

    /**
     * Bloquea la fila del local (SELECT ... FOR UPDATE) dentro de una transacción
     * para garantizar como máximo una alerta activa por local y tipo.
     */
    Optional<Local> bloquearPorId(long localId);
}
