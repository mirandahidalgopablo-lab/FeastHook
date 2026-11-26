package com.feasthook.persistencia;

import com.feasthook.modelo.Voto;

import java.time.LocalDate;
import java.util.List;

public interface VotoRepository {

    Voto guardar(Voto voto);

    List<Voto> votosDelReporte(long reporteId);

    int contarDeUsuarioEnNoche(long usuarioId, LocalDate nocheOperativa);

    boolean existeVoto(long reporteId, long usuarioId);
}
