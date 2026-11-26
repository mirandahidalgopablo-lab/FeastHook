package com.feasthook.modelo;

import java.time.LocalDate;

public class EventoNoche {

    private Long id;
    private Long localId;
    private LocalDate nocheOperativa;
    private String titulo;
    private String descripcion;

    public EventoNoche() {
    }

    public EventoNoche(Long id, Long localId, LocalDate nocheOperativa, String titulo, String descripcion) {
        this.id = id;
        this.localId = localId;
        this.nocheOperativa = nocheOperativa;
        this.titulo = titulo;
        this.descripcion = descripcion;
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

    public LocalDate getNocheOperativa() {
        return nocheOperativa;
    }

    public void setNocheOperativa(LocalDate nocheOperativa) {
        this.nocheOperativa = nocheOperativa;
    }

    public String getTitulo() {
        return titulo;
    }

    public void setTitulo(String titulo) {
        this.titulo = titulo;
    }

    public String getDescripcion() {
        return descripcion;
    }

    public void setDescripcion(String descripcion) {
        this.descripcion = descripcion;
    }
}
