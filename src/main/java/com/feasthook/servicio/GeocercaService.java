package com.feasthook.servicio;

import com.feasthook.config.Configuracion;
import com.feasthook.excepcion.DatoInvalidoException;
import com.feasthook.excepcion.DesplazamientoImposibleException;
import com.feasthook.excepcion.FueraDeGeocercaException;
import com.feasthook.excepcion.PrecisionInsuficienteException;
import com.feasthook.modelo.Coordenada;
import com.feasthook.modelo.Local;

import java.time.Duration;
import java.time.Instant;

/**
 * Validaciones espaciales y de velocidad de desplazamiento (RN-01.1, RN-01.2, RN-01.5).
 */
public class GeocercaService {

    private final double radioGeocerca;
    private final double precisionMax;
    private final double velMaxKmh;

    public GeocercaService(Configuracion config) {
        this.radioGeocerca = config.decimal("geocerca.radio");
        this.precisionMax = config.decimal("geocerca.precisionMax");
        this.velMaxKmh = config.decimal("reporte.velMaxKmh");
    }

    /**
     * Comprueba precisión y distancia de Haversine hasta el local.
     * Devuelve la distancia calculada en metros para guardarla sin persistir la coordenada (RNF-02).
     */
    public double validarPresencia(Coordenada posicion, double precisionMetros, Local local) {
        if (posicion == null) {
            throw new DatoInvalidoException("Debes fijar tu ubicación en el mapa antes de continuar");
        }
        // RN-01.2: precisión declarada <= precisionMax
        if (precisionMetros < 0 || precisionMetros > precisionMax) {
            throw new PrecisionInsuficienteException(precisionMetros, precisionMax);
        }
        // RN-01.1: distancia de Haversine <= radioGeocerca
        double distancia = posicion.distanciaMetros(local.getUbicacion());
        if (distancia > radioGeocerca) {
            throw new FueraDeGeocercaException(distancia, radioGeocerca);
        }
        return distancia;
    }

    /**
     * RN-01.5: si el último reporte fue en otro local L' en t', distancia(L, L') / (t - t') <= velMax.
     */
    public void validarDesplazamiento(Local localActual, Local localAnterior, Instant instanteAnterior, Instant ahora) {
        if (localAnterior == null || localAnterior.getId().equals(localActual.getId())) {
            return;
        }
        double distanciaKm = localAnterior.getUbicacion().distanciaMetros(localActual.getUbicacion()) / 1000.0;
        long segundos = Duration.between(instanteAnterior, ahora).toSeconds();
        if (segundos <= 0) {
            if (distanciaKm > 0) {
                throw new DesplazamientoImposibleException(
                        "Desplazamiento imposible desde " + localAnterior.getNombre() + " en el mismo instante");
            }
            return;
        }
        double velocidadKmh = distanciaKm / (segundos / 3600.0);
        if (velocidadKmh > velMaxKmh) {
            throw new DesplazamientoImposibleException(String.format(
                    "Desplazamiento imposible desde %s (%.0f km/h; máximo permitido %.0f km/h)",
                    localAnterior.getNombre(), velocidadKmh, velMaxKmh));
        }
    }
}
