package com.feasthook.modelo;

import java.time.Instant;

public class Usuario {

    private Long id;
    private String alias;
    private String email;
    private String passwordHash;
    private Rol rol;
    private Reputacion reputacion;
    private EstadoCuenta estado;
    private String motivoSuspension;
    private boolean esSimulado;
    private PerfilSimulado perfilSimulado;
    private Instant fechaAlta;

    public Usuario() {
    }

    public Usuario(Long id, String alias, String email, String passwordHash, Rol rol,
                   Reputacion reputacion, EstadoCuenta estado, String motivoSuspension,
                   boolean esSimulado, PerfilSimulado perfilSimulado, Instant fechaAlta) {
        this.id = id;
        this.alias = alias;
        this.email = email;
        this.passwordHash = passwordHash;
        this.rol = rol;
        this.reputacion = reputacion;
        this.estado = estado;
        this.motivoSuspension = motivoSuspension;
        this.esSimulado = esSimulado;
        this.perfilSimulado = perfilSimulado;
        this.fechaAlta = fechaAlta;
    }

    // RN-01.6: los promotores y cuentas suspendidas no pueden emitir reportes
    public boolean puedeReportar() {
        return rol != Rol.PROMOTOR && estaActiva();
    }

    public boolean estaActiva() {
        return estado == EstadoCuenta.ACTIVA;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getAlias() {
        return alias;
    }

    public void setAlias(String alias) {
        this.alias = alias;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public void setPasswordHash(String passwordHash) {
        this.passwordHash = passwordHash;
    }

    public Rol getRol() {
        return rol;
    }

    public void setRol(Rol rol) {
        this.rol = rol;
    }

    public Reputacion getReputacion() {
        return reputacion;
    }

    public void setReputacion(Reputacion reputacion) {
        this.reputacion = reputacion;
    }

    public EstadoCuenta getEstado() {
        return estado;
    }

    public void setEstado(EstadoCuenta estado) {
        this.estado = estado;
    }

    public String getMotivoSuspension() {
        return motivoSuspension;
    }

    public void setMotivoSuspension(String motivoSuspension) {
        this.motivoSuspension = motivoSuspension;
    }

    public boolean isEsSimulado() {
        return esSimulado;
    }

    public void setEsSimulado(boolean esSimulado) {
        this.esSimulado = esSimulado;
    }

    public PerfilSimulado getPerfilSimulado() {
        return perfilSimulado;
    }

    public void setPerfilSimulado(PerfilSimulado perfilSimulado) {
        this.perfilSimulado = perfilSimulado;
    }

    public Instant getFechaAlta() {
        return fechaAlta;
    }

    public void setFechaAlta(Instant fechaAlta) {
        this.fechaAlta = fechaAlta;
    }
}
