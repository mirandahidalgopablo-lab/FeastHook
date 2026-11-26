package com.feasthook.persistencia.jdbc;

import com.feasthook.excepcion.PersistenciaException;
import com.feasthook.modelo.Notificacion;
import com.feasthook.persistencia.NotificacionRepository;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;

public class JdbcNotificacionRepository implements NotificacionRepository {

    private final TransactionManager tm;

    public JdbcNotificacionRepository(TransactionManager tm) {
        this.tm = tm;
    }

    @Override
    public Notificacion guardar(Notificacion notificacion) {
        String sql = "INSERT IGNORE INTO notificacion (alerta_id, usuario_id, leida, fecha) VALUES (?, ?, ?, ?)";
        Connection con = null;
        try {
            con = tm.conexionActual();
            try (PreparedStatement ps = con.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
                ps.setLong(1, notificacion.getAlertaId());
                ps.setLong(2, notificacion.getUsuarioId());
                ps.setBoolean(3, notificacion.isLeida());
                ps.setTimestamp(4, Timestamp.valueOf(LocalDateTime.ofInstant(notificacion.getFecha(), ZoneOffset.UTC)));
                ps.executeUpdate();
                try (ResultSet claves = ps.getGeneratedKeys()) {
                    if (claves.next()) {
                        notificacion.setId(claves.getLong(1));
                    }
                }
                return notificacion;
            }
        } catch (SQLException e) {
            throw new PersistenciaException("Error al guardar notificación", e);
        } finally {
            tm.liberarConexion(con);
        }
    }

    @Override
    public List<Notificacion> listarPorUsuario(long usuarioId) {
        String sql = "SELECT id, alerta_id, usuario_id, leida, fecha "
                + "FROM notificacion WHERE usuario_id = ? ORDER BY fecha DESC";
        List<Notificacion> resultado = new ArrayList<>();
        Connection con = null;
        try {
            con = tm.conexionActual();
            try (PreparedStatement ps = con.prepareStatement(sql)) {
                ps.setLong(1, usuarioId);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        resultado.add(new Notificacion(
                                rs.getLong("id"),
                                rs.getLong("alerta_id"),
                                rs.getLong("usuario_id"),
                                rs.getBoolean("leida"),
                                rs.getTimestamp("fecha").toLocalDateTime().toInstant(ZoneOffset.UTC)
                        ));
                    }
                }
            }
            return resultado;
        } catch (SQLException e) {
            throw new PersistenciaException("Error al listar notificaciones del usuario " + usuarioId, e);
        } finally {
            tm.liberarConexion(con);
        }
    }

    @Override
    public int contarNoLeidas(long usuarioId) {
        String sql = "SELECT COUNT(*) FROM notificacion WHERE usuario_id = ? AND leida = FALSE";
        Connection con = null;
        try {
            con = tm.conexionActual();
            try (PreparedStatement ps = con.prepareStatement(sql)) {
                ps.setLong(1, usuarioId);
                try (ResultSet rs = ps.executeQuery()) {
                    return rs.next() ? rs.getInt(1) : 0;
                }
            }
        } catch (SQLException e) {
            throw new PersistenciaException("Error al contar notificaciones no leídas", e);
        } finally {
            tm.liberarConexion(con);
        }
    }

    @Override
    public void marcarLeida(long notificacionId) {
        String sql = "UPDATE notificacion SET leida = TRUE WHERE id = ?";
        Connection con = null;
        try {
            con = tm.conexionActual();
            try (PreparedStatement ps = con.prepareStatement(sql)) {
                ps.setLong(1, notificacionId);
                ps.executeUpdate();
            }
        } catch (SQLException e) {
            throw new PersistenciaException("Error al marcar notificación como leída", e);
        } finally {
            tm.liberarConexion(con);
        }
    }
}
