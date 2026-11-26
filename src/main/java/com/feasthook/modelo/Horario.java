package com.feasthook.modelo;

import java.time.DayOfWeek;
import java.time.LocalTime;

public class Horario {

    private Long id;
    private Long localId;
    private DayOfWeek dia;
    private LocalTime apertura;
    private LocalTime cierre;

    public Horario() {
    }

    public Horario(Long id, Long localId, DayOfWeek dia, LocalTime apertura, LocalTime cierre) {
        this.id = id;
        this.localId = localId;
        this.dia = dia;
        this.apertura = apertura;
        this.cierre = cierre;
    }

    public boolean cruzaMedianoche() {
        return !cierre.isAfter(apertura);
    }

    public boolean contiene(LocalTime hora) {
        if (hora == null) {
            return false;
        }
        if (!cruzaMedianoche()) {
            return !hora.isBefore(apertura) && hora.isBefore(cierre);
        }
        return !hora.isBefore(apertura) || hora.isBefore(cierre);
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

    public DayOfWeek getDia() {
        return dia;
    }

    public void setDia(DayOfWeek dia) {
        this.dia = dia;
    }

    public LocalTime getApertura() {
        return apertura;
    }

    public void setApertura(LocalTime apertura) {
        this.apertura = apertura;
    }

    public LocalTime getCierre() {
        return cierre;
    }

    public void setCierre(LocalTime cierre) {
        this.cierre = cierre;
    }
}
