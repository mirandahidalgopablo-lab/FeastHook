package com.feasthook.modelo;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;

public class Reporte {

    private Long id;
    private Long usuarioId;
    private Long localId;
    private Instant instante;
    private LocalDate nocheOperativa;
    private Integer nivelAforo;
    private Integer colaMin;
    private BigDecimal precioEntrada;
    private BigDecimal precioCopa;
    private double distanciaM;
    private EstadoReporte estado;
    private Long simulacionId;
    private Boolean esMalicioso;

    public Reporte() {
    }

    public Reporte(Long id, Long usuarioId, Long localId, Instant instante, LocalDate nocheOperativa,
                   Integer nivelAforo, Integer colaMin, BigDecimal precioEntrada, BigDecimal precioCopa,
                   double distanciaM, EstadoReporte estado, Long simulacionId, Boolean esMalicioso) {
        this.id = id;
        this.usuarioId = usuarioId;
        this.localId = localId;
        this.instante = instante;
        this.nocheOperativa = nocheOperativa;
        this.nivelAforo = nivelAforo;
        this.colaMin = colaMin;
        this.precioEntrada = precioEntrada;
        this.precioCopa = precioCopa;
        this.distanciaM = distanciaM;
        this.estado = estado;
        this.simulacionId = simulacionId;
        this.esMalicioso = esMalicioso;
    }

    public double edadMinutos(Instant ahora) {
        return Duration.between(instante, ahora).toSeconds() / 60.0;
    }

    // RN-02: solo intervienen los reportes en estado VALIDO o CONSENSUADO
    public boolean cuentaParaConsenso() {
        return estado == EstadoReporte.VALIDO || estado == EstadoReporte.CONSENSUADO;
    }

    public void cambiarEstado(EstadoReporte nuevo) {
        this.estado = nuevo;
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

    public Long getLocalId() {
        return localId;
    }

    public void setLocalId(Long localId) {
        this.localId = localId;
    }

    public Instant getInstante() {
        return instante;
    }

    public void setInstante(Instant instante) {
        this.instante = instante;
    }

    public LocalDate getNocheOperativa() {
        return nocheOperativa;
    }

    public void setNocheOperativa(LocalDate nocheOperativa) {
        this.nocheOperativa = nocheOperativa;
    }

    public Integer getNivelAforo() {
        return nivelAforo;
    }

    public void setNivelAforo(Integer nivelAforo) {
        this.nivelAforo = nivelAforo;
    }

    public Integer getColaMin() {
        return colaMin;
    }

    public void setColaMin(Integer colaMin) {
        this.colaMin = colaMin;
    }

    public BigDecimal getPrecioEntrada() {
        return precioEntrada;
    }

    public void setPrecioEntrada(BigDecimal precioEntrada) {
        this.precioEntrada = precioEntrada;
    }

    public BigDecimal getPrecioCopa() {
        return precioCopa;
    }

    public void setPrecioCopa(BigDecimal precioCopa) {
        this.precioCopa = precioCopa;
    }

    public double getDistanciaM() {
        return distanciaM;
    }

    public void setDistanciaM(double distanciaM) {
        this.distanciaM = distanciaM;
    }

    public EstadoReporte getEstado() {
        return estado;
    }

    public void setEstado(EstadoReporte estado) {
        this.estado = estado;
    }

    public Long getSimulacionId() {
        return simulacionId;
    }

    public void setSimulacionId(Long simulacionId) {
        this.simulacionId = simulacionId;
    }

    public Boolean getEsMalicioso() {
        return esMalicioso;
    }

    public void setEsMalicioso(Boolean esMalicioso) {
        this.esMalicioso = esMalicioso;
    }
}
