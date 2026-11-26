package com.feasthook.modelo;

import java.time.Instant;

public class Notificacion {

    private Long id;
    private Long alertaId;
    private Long usuarioId;
    private boolean leida;
    private Instant fecha;

    public Notificacion() {
    }

    public Notificacion(Long id, Long alertaId, Long usuarioId, boolean leida, Instant fecha) {
        this.id = id;
        this.alertaId = alertaId;
        this.usuarioId = usuarioId;
        this.leida = leida;
        this.fecha = fecha;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getAlertaId() {
        return alertaId;
    }

    public void setAlertaId(Long alertaId) {
        this.alertaId = alertaId;
    }

    public Long getUsuarioId() {
        return usuarioId;
    }

    public void setUsuarioId(Long usuarioId) {
        this.usuarioId = usuarioId;
    }

    public boolean isLeida() {
        return leida;
    }

    public void setLeida(boolean leida) {
        this.leida = leida;
    }

    public Instant getFecha() {
        return fecha;
    }

    public void setFecha(Instant fecha) {
        this.fecha = fecha;
    }
}
