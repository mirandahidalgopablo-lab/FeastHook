package com.feasthook.modelo;

import java.time.Instant;

public class Alerta {

    private Long id;
    private Long localId;
    private TipoAlerta tipo;
    private Instant inicio;
    private Instant fin;
    private String valorDetectado;

    public Alerta() {
    }

    public Alerta(Long id, Long localId, TipoAlerta tipo, Instant inicio, Instant fin, String valorDetectado) {
        this.id = id;
        this.localId = localId;
        this.tipo = tipo;
        this.inicio = inicio;
        this.fin = fin;
        this.valorDetectado = valorDetectado;
    }

    public boolean estaActiva() {
        return fin == null;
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

    public TipoAlerta getTipo() {
        return tipo;
    }

    public void setTipo(TipoAlerta tipo) {
        this.tipo = tipo;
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

    public String getValorDetectado() {
        return valorDetectado;
    }

    public void setValorDetectado(String valorDetectado) {
        this.valorDetectado = valorDetectado;
    }
}
