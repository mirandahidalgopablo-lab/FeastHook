package com.feasthook.modelo;

import java.math.BigDecimal;
import java.time.Instant;

public class Voto {

    private Long id;
    private Long reporteId;
    private Long usuarioId;
    private Instant instante;
    private boolean confirma;
    private BigDecimal peso;

    public Voto() {
    }

    public Voto(Long id, Long reporteId, Long usuarioId, Instant instante, boolean confirma, BigDecimal peso) {
        this.id = id;
        this.reporteId = reporteId;
        this.usuarioId = usuarioId;
        this.instante = instante;
        this.confirma = confirma;
        this.peso = peso;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getReporteId() {
        return reporteId;
    }

    public void setReporteId(Long reporteId) {
        this.reporteId = reporteId;
    }

    public Long getUsuarioId() {
        return usuarioId;
    }

    public void setUsuarioId(Long usuarioId) {
        this.usuarioId = usuarioId;
    }

    public Instant getInstante() {
        return instante;
    }

    public void setInstante(Instant instante) {
        this.instante = instante;
    }

    public boolean isConfirma() {
        return confirma;
    }

    public void setConfirma(boolean confirma) {
        this.confirma = confirma;
    }

    public BigDecimal getPeso() {
        return peso;
    }

    public void setPeso(BigDecimal peso) {
        this.peso = peso;
    }
}
