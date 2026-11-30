package com.feasthook.servicio;

import com.feasthook.excepcion.DatoInvalidoException;
import com.feasthook.excepcion.OperacionNoPermitidaException;
import com.feasthook.modelo.EstadoCuenta;
import com.feasthook.modelo.EstadoReporte;
import com.feasthook.modelo.Local;
import com.feasthook.modelo.Reporte;
import com.feasthook.modelo.Rol;
import com.feasthook.modelo.Usuario;
import com.feasthook.persistencia.LocalRepository;
import com.feasthook.persistencia.ReporteRepository;
import com.feasthook.persistencia.UsuarioRepository;
import com.feasthook.persistencia.jdbc.TransactionManager;

import java.util.ArrayList;
import java.util.List;

/**
 * Operaciones del administrador: gestión de locales, asignación de promotores,
 * moderación de reportes sospechosos y suspensión de cuentas (RF-04 a RF-06, RF-23).
 */
public class AdminService {

    private final LocalRepository localRepository;
    private final UsuarioRepository usuarioRepository;
    private final ReporteRepository reporteRepository;
    private final ReputacionService reputacionService;
    private final TransactionManager transactionManager;

    public AdminService(LocalRepository localRepository,
                        UsuarioRepository usuarioRepository,
                        ReporteRepository reporteRepository,
                        ReputacionService reputacionService,
                        TransactionManager transactionManager) {
        this.localRepository = localRepository;
        this.usuarioRepository = usuarioRepository;
        this.reporteRepository = reporteRepository;
        this.reputacionService = reputacionService;
        this.transactionManager = transactionManager;
    }

    public List<Local> listarTodosLocales() {
        return localRepository.listarTodos();
    }

    public List<Usuario> listarUsuarios() {
        return usuarioRepository.listarTodos();
    }

    public List<Usuario> listarPromotores() {
        List<Usuario> promotores = new ArrayList<>();
        for (Usuario u : usuarioRepository.listarTodos()) {
            if (u.getRol() == Rol.PROMOTOR && u.estaActiva()) {
                promotores.add(u);
            }
        }
        return promotores;
    }

    public Local guardarLocal(Usuario admin, Local local) {
        verificarAdmin(admin);
        if (local.getNombre() == null || local.getNombre().isBlank()) {
            throw new DatoInvalidoException("El nombre del local es obligatorio");
        }
        if (local.getDireccion() == null || local.getDireccion().isBlank()) {
            throw new DatoInvalidoException("La dirección del local es obligatoria");
        }
        if (local.getTipo() == null) {
            throw new DatoInvalidoException("Selecciona el tipo de local");
        }
        if (local.getAforoLegal() <= 0) {
            throw new DatoInvalidoException("El aforo legal debe ser mayor que 0");
        }
        if (local.getPromotorId() != null) {
            Usuario promotor = usuarioRepository.buscarPorId(local.getPromotorId())
                    .orElseThrow(() -> new DatoInvalidoException("Promotor no encontrado"));
            if (promotor.getRol() != Rol.PROMOTOR) {
                throw new DatoInvalidoException("El usuario asignado debe tener rol PROMOTOR");
            }
        }
        return localRepository.guardar(local);
    }

    public List<Reporte> listarReportesSospechosos() {
        return reporteRepository.listarSospechosos();
    }

    public void descartarReporteSospechoso(Usuario admin, long reporteId) {
        verificarAdmin(admin);
        transactionManager.enTransaccion(() -> {
            Reporte reporte = reporteRepository.bloquearParaResolver(reporteId)
                    .orElseThrow(() -> new DatoInvalidoException("El reporte ya no existe"));
            if (reporte.getEstado() != EstadoReporte.SOSPECHOSO) {
                throw new DatoInvalidoException("Solo se pueden descartar aquí reportes en estado SOSPECHOSO");
            }
            reporte.cambiarEstado(EstadoReporte.DESCARTADO);
            reporteRepository.actualizarEstado(reporte.getId(), EstadoReporte.DESCARTADO);
            reputacionService.alResolver(reporte);
        });
    }

    public void suspenderUsuario(Usuario admin, long usuarioId, String motivo) {
        verificarAdmin(admin);
        if (admin.getId().equals(usuarioId)) {
            throw new OperacionNoPermitidaException("No puedes suspender tu propia cuenta");
        }
        String motivoLimpio = motivo == null ? "" : motivo.trim();
        if (motivoLimpio.isEmpty()) {
            throw new DatoInvalidoException("Indica el motivo de la suspensión");
        }
        usuarioRepository.actualizarEstado(usuarioId, EstadoCuenta.SUSPENDIDA, motivoLimpio);
    }

    public void reactivarUsuario(Usuario admin, long usuarioId) {
        verificarAdmin(admin);
        usuarioRepository.actualizarEstado(usuarioId, EstadoCuenta.ACTIVA, null);
    }

    private void verificarAdmin(Usuario admin) {
        if (admin == null || admin.getRol() != Rol.ADMIN) {
            throw new OperacionNoPermitidaException("Operación reservada al administrador");
        }
    }
}
