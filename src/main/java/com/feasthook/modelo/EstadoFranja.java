package com.feasthook.modelo;

import java.math.BigDecimal;
import java.time.Instant;

public class EstadoFranja {

    private Long id;
    private Long localId;
    private Instant franjaInicio;
    private Integer nivelAforo;
    private Integer colaMin;
    private BigDecimal precioEntrada;
    private BigDecimal precioCopa;
    private double fiabilidad;
    private double pesoTotal;
    private int nReportes;
    private Long simulacionId;

    public EstadoFranja() {
    }

    public EstadoFranja(Long id, Long localId, Instant franjaInicio, Integer nivelAforo, Integer colaMin,
                        BigDecimal precioEntrada, BigDecimal precioCopa, double fiabilidad,
                        double pesoTotal, int nReportes, Long simulacionId) {
        this.id = id;
        this.localId = localId;
        this.franjaInicio = franjaInicio;
        this.nivelAforo = nivelAforo;
        this.colaMin = colaMin;
        this.precioEntrada = precioEntrada;
        this.precioCopa = precioCopa;
        this.fiabilidad = fiabilidad;
        this.pesoTotal = pesoTotal;
        this.nReportes = nReportes;
        this.simulacionId = simulacionId;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getLocalId() {
        return localId;
    }

    public void setLocalId(Long localId) {
        this.localId = localId;
    }

    public Instant getFranjaInicio() {
        return franjaInicio;
    }

    public void setFranjaInicio(Instant franjaInicio) {
        this.franjaInicio = franjaInicio;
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

    public double getFiabilidad() {
        return fiabilidad;
    }

    public void setFiabilidad(double fiabilidad) {
        this.fiabilidad = fiabilidad;
    }

    public double getPesoTotal() {
        return pesoTotal;
    }

    public void setPesoTotal(double pesoTotal) {
        this.pesoTotal = pesoTotal;
    }

    public int getnReportes() {
        return nReportes;
    }

    public void setnReportes(int nReportes) {
        this.nReportes = nReportes;
    }

    public Long getSimulacionId() {
        return simulacionId;
    }

    public void setSimulacionId(Long simulacionId) {
        this.simulacionId = simulacionId;
    }
}
