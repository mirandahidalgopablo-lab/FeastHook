package com.feasthook.util;

import com.feasthook.modelo.EstadoLocal;

/**
 * Evento publicado cuando cambia el estado consensuado de un local.
 */
public record EstadoLocalCambiado(long localId, EstadoLocal estado) {
}
