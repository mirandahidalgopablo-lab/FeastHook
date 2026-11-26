package com.feasthook.modelo;

import java.math.BigDecimal;
import java.time.Instant;

public class Simulacion {

    private Long id;
    private Long adminId;
    private long semilla;
    private String parametrosJson;
    private Instant inicio;
    private Instant fin;
    private EstadoSimulacion estado;
    private BigDecimal errorMedioAforo;
    private BigDecimal pctFranjasCorrectas;

    public Simulacion() {
    }

    public Simulacion(Long id, Long adminId, long semilla, String parametrosJson, Instant inicio,
                      Instant fin, EstadoSimulacion estado, BigDecimal errorMedioAforo,
                      BigDecimal pctFranjasCorrectas) {
        this.id = id;
        this.adminId = adminId;
        this.semilla = semilla;
        this.parametrosJson = parametrosJson;
        this.inicio = inicio;
        this.fin = fin;
        this.estado = estado;
        this.errorMedioAforo = errorMedioAforo;
        this.pctFranjasCorrectas = pctFranjasCorrectas;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getAdminId() {
        return adminId;
    }

    public void setAdminId(Long adminId) {
        this.adminId = adminId;
    }

    public long getSemilla() {
        return semilla;
    }

    public void setSemilla(long semilla) {
        this.semilla = semilla;
    }

    public String getParametrosJson() {
        return parametrosJson;
    }

    public void setParametrosJson(String parametrosJson) {
        this.parametrosJson = parametrosJson;
    }

    public Instant getInicio() {
        return inicio;
    }

    public void setInicio(Instant inicio) {
        this.inicio = inicio;
    }

    public Instant getFin() {
        return fin;
    }

    public void setFin(Instant fin) {
        this.fin = fin;
    }

    public EstadoSimulacion getEstado() {
        return estado;
    }

    public void setEstado(EstadoSimulacion estado) {
        this.estado = estado;
    }

    public BigDecimal getErrorMedioAforo() {
        return errorMedioAforo;
    }

    public void setErrorMedioAforo(BigDecimal errorMedioAforo) {
        this.errorMedioAforo = errorMedioAforo;
    }

    public BigDecimal getPctFranjasCorrectas() {
        return pctFranjasCorrectas;
    }

    public void setPctFranjasCorrectas(BigDecimal pctFranjasCorrectas) {
        this.pctFranjasCorrectas = pctFranjasCorrectas;
    }
}
