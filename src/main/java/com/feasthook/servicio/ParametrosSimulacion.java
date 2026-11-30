package com.feasthook.servicio;

import com.feasthook.excepcion.DatoInvalidoException;

import java.time.LocalDate;
import java.util.List;

/**
 * Parámetros de entrada para ejecutar una simulación de noche (RF-24, CU-12).
 */
public record ParametrosSimulacion(
        List<Long> localIds,
        LocalDate nocheOperativa,
        int duracionMinutos,
        int numUsuarios,
        int porcentajeTroll,
        int numGruposCoordinados,
        int tamanoGrupoCoordinado,
        Long localObjetivoGrupoId,
        long semilla,
        int velocidad) {

    public void validar() {
        if (localIds == null || localIds.isEmpty()) {
            throw new DatoInvalidoException("Selecciona al menos un local para simular");
        }
        if (nocheOperativa == null) {
            throw new DatoInvalidoException("Selecciona la fecha de la noche operativa");
        }
        if (duracionMinutos < 15 || duracionMinutos > 480) {
            throw new DatoInvalidoException("La duración debe estar entre 15 y 480 minutos");
        }
        if (numUsuarios < 3 || numUsuarios > 500) {
            throw new DatoInvalidoException("El número de usuarios simulados debe estar entre 3 y 500");
        }
        if (porcentajeTroll < 0 || porcentajeTroll > 100) {
            throw new DatoInvalidoException("El porcentaje de trolls debe estar entre 0 y 100");
        }
        if (numGruposCoordinados < 0 || tamanoGrupoCoordinado < 0) {
            throw new DatoInvalidoException("Los parámetros de grupos coordinados no pueden ser negativos");
        }
        int enGrupos = numGruposCoordinados * tamanoGrupoCoordinado;
        int trolls = (int) Math.round(numUsuarios * (porcentajeTroll / 100.0));
        // CU-12 E-01: parámetros incoherentes se rechazan antes de empezar
        if (enGrupos + trolls > numUsuarios) {
            throw new DatoInvalidoException(
                    "Los usuarios en grupos coordinados + trolls (" + (enGrupos + trolls)
                            + ") superan el total de usuarios (" + numUsuarios + ")");
        }
        if (velocidad <= 0) {
            throw new DatoInvalidoException("La velocidad debe ser mayor que 0");
        }
    }
}
