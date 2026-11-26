package com.feasthook.modelo;

public class Local {

    private Long id;
    private String nombre;
    private TipoLocal tipo;
    private Coordenada ubicacion;
    private String direccion;
    private int aforoLegal;
    private boolean activo;
    private Long promotorId;

    public Local() {
    }

    public Local(Long id, String nombre, TipoLocal tipo, Coordenada ubicacion,
                 String direccion, int aforoLegal, boolean activo, Long promotorId) {
        this.id = id;
        this.nombre = nombre;
        this.tipo = tipo;
        this.ubicacion = ubicacion;
        this.direccion = direccion;
        this.aforoLegal = aforoLegal;
        this.activo = activo;
        this.promotorId = promotorId;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getNombre() {
        return nombre;
    }

    public void setNombre(String nombre) {
        this.nombre = nombre;
    }

    public TipoLocal getTipo() {
        return tipo;
    }

    public void setTipo(TipoLocal tipo) {
        this.tipo = tipo;
    }

    public Coordenada getUbicacion() {
        return ubicacion;
    }

    public void setUbicacion(Coordenada ubicacion) {
        this.ubicacion = ubicacion;
    }

    public String getDireccion() {
        return direccion;
    }

    public void setDireccion(String direccion) {
        this.direccion = direccion;
    }

    public int getAforoLegal() {
        return aforoLegal;
    }

    public void setAforoLegal(int aforoLegal) {
        this.aforoLegal = aforoLegal;
    }

    public boolean isActivo() {
        return activo;
    }

    public void setActivo(boolean activo) {
        this.activo = activo;
    }

    public Long getPromotorId() {
        return promotorId;
    }

    public void setPromotorId(Long promotorId) {
        this.promotorId = promotorId;
    }
}
