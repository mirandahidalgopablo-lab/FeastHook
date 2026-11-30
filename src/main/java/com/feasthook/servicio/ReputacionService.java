package com.feasthook.servicio;

import com.feasthook.app.SesionActual;
import com.feasthook.config.Configuracion;
import com.feasthook.modelo.CambioReputacion;
import com.feasthook.modelo.EstadoReporte;
import com.feasthook.modelo.Reporte;
import com.feasthook.modelo.Reputacion;
import com.feasthook.modelo.Usuario;
import com.feasthook.persistencia.CambioReputacionRepository;
import com.feasthook.persistencia.UsuarioRepository;

import java.math.BigDecimal;
import java.time.Clock;
import java.util.List;
import java.util.Optional;

/**
 * Actualiza la reputación del autor al resolverse un reporte (RN-04.2)
 * y guarda un registro de auditoría en cambio_reputacion.
 */
public class ReputacionService {

    private final UsuarioRepository usuarioRepository;
    private final CambioReputacionRepository cambioReputacionRepository;
    private final SesionActual sesionActual;
    private final Clock reloj;
    private final BigDecimal premio;
    private final BigDecimal castigo;

    public ReputacionService(UsuarioRepository usuarioRepository,
                             CambioReputacionRepository cambioReputacionRepository,
                             SesionActual sesionActual,
                             Configuracion config,
                             Clock reloj) {
        this.usuarioRepository = usuarioRepository;
        this.cambioReputacionRepository = cambioReputacionRepository;
        this.sesionActual = sesionActual;
        this.reloj = reloj;
        this.premio = new BigDecimal(config.texto("reputacion.premio"));
        this.castigo = new BigDecimal(config.texto("reputacion.castigo"));
    }

    /**
     * RN-04.2: +0.05 si CONSENSUADO, -0.15 si DESCARTADO, recortado a [0.10, 2.00].
     * Debe llamarse dentro de la misma transacción que cambia el estado del reporte.
     */
    public void alResolver(Reporte reporte) {
        if (reporte == null) {
            return;
        }
        BigDecimal delta;
        String motivo;
        if (reporte.getEstado() == EstadoReporte.CONSENSUADO) {
            delta = premio;
            motivo = "Reporte consensuado (#" + reporte.getId() + ")";
        } else if (reporte.getEstado() == EstadoReporte.DESCARTADO) {
            delta = castigo.negate();
            motivo = "Reporte descartado (#" + reporte.getId() + ")";
        } else {
            return;
        }

        Optional<Usuario> autorOpt = usuarioRepository.buscarPorId(reporte.getUsuarioId());
        if (autorOpt.isEmpty()) {
            return;
        }
        Usuario autor = autorOpt.get();
        Reputacion nueva = autor.getReputacion().aplicar(delta);

        usuarioRepository.actualizarReputacion(autor.getId(), nueva);
        cambioReputacionRepository.guardar(new CambioReputacion(
                null,
                autor.getId(),
                reporte.getId(),
                delta,
                nueva.valor(),
                motivo,
                reloj.instant()
        ));

        Usuario enSesion = sesionActual.getUsuario();
        if (enSesion != null && enSesion.getId().equals(autor.getId())) {
            enSesion.setReputacion(nueva);
        }
    }

    public List<CambioReputacion> historialDe(long usuarioId) {
        return cambioReputacionRepository.listarPorUsuario(usuarioId);
    }

    public Optional<Usuario> recargarUsuario(long usuarioId) {
        return usuarioRepository.buscarPorId(usuarioId);
    }
}
