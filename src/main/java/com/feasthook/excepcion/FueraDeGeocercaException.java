package com.feasthook.excepcion;

public class FueraDeGeocercaException extends ReglaNegocioException {

    private final double distanciaMetros;
    private final double radioMaximo;

    public FueraDeGeocercaException(double distanciaMetros, double radioMaximo) {
        super(String.format("Estás a %.0f m del local (el máximo permitido son %.0f m)", distanciaMetros, radioMaximo));
        this.distanciaMetros = distanciaMetros;
        this.radioMaximo = radioMaximo;
    }

    public double getDistanciaMetros() {
        return distanciaMetros;
    }

    public double getRadioMaximo() {
        return radioMaximo;
    }
}
