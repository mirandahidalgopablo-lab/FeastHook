package com.feasthook.app;

import com.feasthook.modelo.Coordenada;
import com.feasthook.modelo.Usuario;

/**
 * Mantiene en memoria el usuario logueado (null si entra como invitado)
 * y su ubicación simulada actual (RNF-02: nunca se guarda en base de datos).
 */
public class SesionActual {

    private Usuario usuario;
    private Coordenada ubicacionSimulada;
    private double precisionMetros = 20.0;

    public void iniciar(Usuario usuario) {
        this.usuario = usuario;
    }

    public void cerrar() {
        this.usuario = null;
        this.ubicacionSimulada = null;
    }

    public Usuario getUsuario() {
        return usuario;
    }

    public boolean estaAutenticado() {
        return usuario != null;
    }

    public boolean esInvitado() {
        return usuario == null;
    }

    public void establecerUbicacion(Coordenada coord, double precisionMetros) {
        this.ubicacionSimulada = coord;
        this.precisionMetros = precisionMetros;
    }

    public Coordenada getUbicacionSimulada() {
        return ubicacionSimulada;
    }

    public double getPrecisionMetros() {
        return precisionMetros;
    }
}
