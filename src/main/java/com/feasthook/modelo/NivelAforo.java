package com.feasthook.modelo;

/**
 * Representación visual y accesible (RNF-09) de cada nivel de aforo del 1 al 5.
 */
public enum NivelAforo {

    MUY_TRANQUILO(1, "Tranquilo", "●", "#16a34a"),
    TRANQUILO(2, "Tranquilo", "●", "#16a34a"),
    ANIMADO(3, "Animado", "◐", "#ca8a04"),
    LLENO(4, "Lleno", "◕", "#ea580c"),
    A_TOPE(5, "A tope", "!", "#dc2626");

    private final int nivel;
    private final String etiqueta;
    private final String icono;
    private final String colorHex;

    NivelAforo(int nivel, String etiqueta, String icono, String colorHex) {
        this.nivel = nivel;
        this.etiqueta = etiqueta;
        this.icono = icono;
        this.colorHex = colorHex;
    }

    public static NivelAforo desdeNivel(int nivel) {
        return switch (nivel) {
            case 1 -> MUY_TRANQUILO;
            case 2 -> TRANQUILO;
            case 3 -> ANIMADO;
            case 4 -> LLENO;
            case 5 -> A_TOPE;
            default -> throw new IllegalArgumentException("Nivel de aforo fuera de rango (1-5): " + nivel);
        };
    }

    public int getNivel() {
        return nivel;
    }

    public String getEtiqueta() {
        return etiqueta;
    }

    public String getIcono() {
        return icono;
    }

    public String getColorHex() {
        return colorHex;
    }

    public String textoMarcador() {
        return nivel + "/5 " + etiqueta;
    }

    public String textoFicha() {
        return nivel + "/5 · " + etiqueta;
    }
}
