package com.feasthook.modelo;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalTime;

public class TramoPrecio {

    private Long id;
    private Long localId;
    private DayOfWeek dia;
    private LocalTime inicio;
    private LocalTime fin;
    private BigDecimal precioEntrada;
    private int consumicionesIncluidas;

    public TramoPrecio() {
    }

    public TramoPrecio(Long id, Long localId, DayOfWeek dia, LocalTime inicio, LocalTime fin,
                       BigDecimal precioEntrada, int consumicionesIncluidas) {
        this.id = id;
        this.localId = localId;
        this.dia = dia;
        this.inicio = inicio;
        this.fin = fin;
        this.precioEntrada = precioEntrada;
        this.consumicionesIncluidas = consumicionesIncluidas;
    }

    /**
     * Comprueba si este tramo se solapa con otro dentro de la misma noche operativa (RN-05.2).
     * Pasa las horas a minutos desde las 18:00 para manejar bien el cruce de medianoche.
     */
    public boolean seSolapaCon(TramoPrecio otro) {
        if (otro == null || this.dia != otro.dia) {
            return false;
        }
        int iniA = minutosDesdeInicioNoche(this.inicio);
        int finA = minutosDesdeInicioNoche(this.fin);
        int iniB = minutosDesdeInicioNoche(otro.inicio);
        int finB = minutosDesdeInicioNoche(otro.fin);
        return iniA < finB && iniB < finA;
    }

    public boolean contiene(LocalTime hora) {
        if (hora == null) {
            return false;
        }
        int mHora = minutosDesdeInicioNoche(hora);
        int mIni = minutosDesdeInicioNoche(inicio);
        int mFin = minutosDesdeInicioNoche(fin);
        return mHora >= mIni && mHora < mFin;
    }

    public static int minutosDesdeInicioNoche(LocalTime hora) {
        int minutos = hora.getHour() * 60 + hora.getMinute();
        if (hora.getHour() >= 18) {
            return minutos - 18 * 60;
        }
        return minutos + 6 * 60;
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

    public LocalTime getInicio() {
        return inicio;
    }

    public void setInicio(LocalTime inicio) {
        this.inicio = inicio;
    }

    public LocalTime getFin() {
        return fin;
    }

    public void setFin(LocalTime fin) {
        this.fin = fin;
    }

    public BigDecimal getPrecioEntrada() {
        return precioEntrada;
    }

    public void setPrecioEntrada(BigDecimal precioEntrada) {
        this.precioEntrada = precioEntrada;
    }

    public int getConsumicionesIncluidas() {
        return consumicionesIncluidas;
    }

    public void setConsumicionesIncluidas(int consumicionesIncluidas) {
        this.consumicionesIncluidas = consumicionesIncluidas;
    }
}
