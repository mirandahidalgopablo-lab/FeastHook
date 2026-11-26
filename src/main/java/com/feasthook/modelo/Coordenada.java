package com.feasthook.modelo;

/**
 * Coordenada geográfica inmutable. Calcula distancias en metros con la fórmula de Haversine.
 */
public record Coordenada(double latitud, double longitud) {

    private static final double RADIO_TIERRA_METROS = 6_371_000.0;

    public Coordenada {
        if (Double.isNaN(latitud) || latitud < -90.0 || latitud > 90.0) {
            throw new IllegalArgumentException("Latitud fuera de rango [-90, 90]: " + latitud);
        }
        if (Double.isNaN(longitud) || longitud < -180.0 || longitud > 180.0) {
            throw new IllegalArgumentException("Longitud fuera de rango [-180, 180]: " + longitud);
        }
    }

    public double distanciaMetros(Coordenada otra) {
        if (otra == null) {
            throw new IllegalArgumentException("La coordenada destino no puede ser nula");
        }
        double lat1 = Math.toRadians(this.latitud);
        double lat2 = Math.toRadians(otra.latitud);
        double dLat = Math.toRadians(otra.latitud - this.latitud);
        double dLon = Math.toRadians(otra.longitud - this.longitud);

        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(lat1) * Math.cos(lat2)
                * Math.sin(dLon / 2) * Math.sin(dLon / 2);
        double c = 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
        return RADIO_TIERRA_METROS * c;
    }
}
