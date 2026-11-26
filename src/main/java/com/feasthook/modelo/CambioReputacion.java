package com.feasthook.modelo;

import java.math.BigDecimal;
import java.time.Instant;

public class CambioReputacion {

    private Long id;
    private Long usuarioId;
    private Long reporteId;
    private BigDecimal delta;
    private BigDecimal valorResultante;
    private String motivo;
    private Instant instante;

    public CambioReputacion() {
    }

    public CambioReputacion(Long id, Long usuarioId, Long reporteId, BigDecimal delta,
                            BigDecimal valorResultante, String motivo, Instant instante) {
        this.id = id;
        this.usuarioId = usuarioId;
        this.reporteId = reporteId;
        this.delta = delta;
        this.valorResultante = valorResultante;
        this.motivo = motivo;
        this.instante = instante;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getUsuarioId() {
        return usuarioId;
    }

    public void setUsuarioId(Long usuarioId) {
        this.usuarioId = usuarioId;
    }

    public Long getReporteId() {
        return reporteId;
    }

    public void setReporteId(Long reporteId) {
        this.reporteId = reporteId;
    }

    public BigDecimal getDelta() {
        return delta;
    }

    public void setDelta(BigDecimal delta) {
        this.delta = delta;
    }

    public BigDecimal getValorResultante() {
        return valorResultante;
    }

    public void setValorResultante(BigDecimal valorResultante) {
        this.valorResultante = valorResultante;
    }

    public String getMotivo() {
        return motivo;
    }

    public void setMotivo(String motivo) {
        this.motivo = motivo;
    }

    public Instant getInstante() {
        return instante;
    }

    public void setInstante(Instant instante) {
        this.instante = instante;
    }
}
