package com.feasthook.modelo;

public enum TipoLocal {
    DISCOTECA("Discoteca"),
    PUB("Pub"),
    BAR_COPAS("Bar de copas");

    private final String etiqueta;

    TipoLocal(String etiqueta) {
        this.etiqueta = etiqueta;
    }

    public String getEtiqueta() {
        return etiqueta;
    }
}
