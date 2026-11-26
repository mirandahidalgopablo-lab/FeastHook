package com.feasthook.persistencia.jdbc;

import com.feasthook.excepcion.PersistenciaException;
import com.feasthook.persistencia.FavoritoRepository;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;

public class JdbcFavoritoRepository implements FavoritoRepository {

    private final TransactionManager tm;

    public JdbcFavoritoRepository(TransactionManager tm) {
        this.tm = tm;
    }

    @Override
    public void agregar(long usuarioId, long localId, Instant fecha) {
        String sql = "INSERT IGNORE INTO favorito (usuario_id, local_id, fecha) VALUES (?, ?, ?)";
        Connection con = null;
        try {
            con = tm.conexionActual();
            try (PreparedStatement ps = con.prepareStatement(sql)) {
                ps.setLong(1, usuarioId);
                ps.setLong(2, localId);
                ps.setTimestamp(3, Timestamp.valueOf(LocalDateTime.ofInstant(fecha, ZoneOffset.UTC)));
                ps.executeUpdate();
            }
        } catch (SQLException e) {
            throw new PersistenciaException("Error al añadir favorito", e);
        } finally {
            tm.liberarConexion(con);
        }
    }

    @Override
    public void eliminar(long usuarioId, long localId) {
        String sql = "DELETE FROM favorito WHERE usuario_id = ? AND local_id = ?";
        Connection con = null;
        try {
            con = tm.conexionActual();
            try (PreparedStatement ps = con.prepareStatement(sql)) {
                ps.setLong(1, usuarioId);
                ps.setLong(2, localId);
                ps.executeUpdate();
            }
        } catch (SQLException e) {
            throw new PersistenciaException("Error al eliminar favorito", e);
        } finally {
            tm.liberarConexion(con);
        }
    }

    @Override
    public boolean esFavorito(long usuarioId, long localId) {
        String sql = "SELECT 1 FROM favorito WHERE usuario_id = ? AND local_id = ? LIMIT 1";
        Connection con = null;
        try {
            con = tm.conexionActual();
            try (PreparedStatement ps = con.prepareStatement(sql)) {
                ps.setLong(1, usuarioId);
                ps.setLong(2, localId);
                try (ResultSet rs = ps.executeQuery()) {
                    return rs.next();
                }
            }
        } catch (SQLException e) {
            throw new PersistenciaException("Error al comprobar favorito", e);
        } finally {
            tm.liberarConexion(con);
        }
    }

    @Override
    public List<Long> listarLocalesFavoritos(long usuarioId) {
        return listarIds("SELECT local_id FROM favorito WHERE usuario_id = ? ORDER BY fecha DESC", usuarioId);
    }

    @Override
    public List<Long> listarUsuariosConFavorito(long localId) {
        return listarIds("SELECT usuario_id FROM favorito WHERE local_id = ?", localId);
    }

    private List<Long> listarIds(String sql, long param) {
        List<Long> ids = new ArrayList<>();
        Connection con = null;
        try {
            con = tm.conexionActual();
            try (PreparedStatement ps = con.prepareStatement(sql)) {
                ps.setLong(1, param);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        ids.add(rs.getLong(1));
                    }
                }
            }
            return ids;
        } catch (SQLException e) {
            throw new PersistenciaException("Error al consultar favoritos", e);
        } finally {
            tm.liberarConexion(con);
        }
    }
}
