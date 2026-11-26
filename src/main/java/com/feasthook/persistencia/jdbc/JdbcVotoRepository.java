package com.feasthook.persistencia.jdbc;

import com.feasthook.excepcion.PersistenciaException;
import com.feasthook.modelo.Voto;
import com.feasthook.persistencia.VotoRepository;

import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;

public class JdbcVotoRepository implements VotoRepository {

    private final TransactionManager tm;

    public JdbcVotoRepository(TransactionManager tm) {
        this.tm = tm;
    }

    @Override
    public Voto guardar(Voto voto) {
        String sql = "INSERT INTO voto (reporte_id, usuario_id, instante, confirma, peso) VALUES (?, ?, ?, ?, ?)";
        Connection con = null;
        try {
            con = tm.conexionActual();
            try (PreparedStatement ps = con.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
                ps.setLong(1, voto.getReporteId());
                ps.setLong(2, voto.getUsuarioId());
                ps.setTimestamp(3, Timestamp.valueOf(LocalDateTime.ofInstant(voto.getInstante(), ZoneOffset.UTC)));
                ps.setBoolean(4, voto.isConfirma());
                ps.setBigDecimal(5, voto.getPeso());
                ps.executeUpdate();
                try (ResultSet claves = ps.getGeneratedKeys()) {
                    if (claves.next()) {
                        voto.setId(claves.getLong(1));
                    }
                }
                return voto;
            }
        } catch (SQLException e) {
            throw new PersistenciaException("Error al guardar voto", e);
        } finally {
            tm.liberarConexion(con);
        }
    }

    @Override
    public List<Voto> votosDelReporte(long reporteId) {
        String sql = "SELECT id, reporte_id, usuario_id, instante, confirma, peso "
                + "FROM voto WHERE reporte_id = ? ORDER BY instante";
        List<Voto> resultado = new ArrayList<>();
        Connection con = null;
        try {
            con = tm.conexionActual();
            try (PreparedStatement ps = con.prepareStatement(sql)) {
                ps.setLong(1, reporteId);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        resultado.add(new Voto(
                                rs.getLong("id"),
                                rs.getLong("reporte_id"),
                                rs.getLong("usuario_id"),
                                rs.getTimestamp("instante").toLocalDateTime().toInstant(ZoneOffset.UTC),
                                rs.getBoolean("confirma"),
                                rs.getBigDecimal("peso")
                        ));
                    }
                }
            }
            return resultado;
        } catch (SQLException e) {
            throw new PersistenciaException("Error al listar votos del reporte " + reporteId, e);
        } finally {
            tm.liberarConexion(con);
        }
    }

    @Override
    public int contarDeUsuarioEnNoche(long usuarioId, LocalDate nocheOperativa) {
        // Se apoya en la noche_operativa del reporte votado o el rango horario de la noche operativa
        String sql = "SELECT COUNT(*) FROM voto v JOIN reporte r ON v.reporte_id = r.id "
                + "WHERE v.usuario_id = ? AND r.noche_operativa = ?";
        Connection con = null;
        try {
            con = tm.conexionActual();
            try (PreparedStatement ps = con.prepareStatement(sql)) {
                ps.setLong(1, usuarioId);
                ps.setDate(2, Date.valueOf(nocheOperativa));
                try (ResultSet rs = ps.executeQuery()) {
                    return rs.next() ? rs.getInt(1) : 0;
                }
            }
        } catch (SQLException e) {
            throw new PersistenciaException("Error al contar votos del usuario en la noche", e);
        } finally {
            tm.liberarConexion(con);
        }
    }

    @Override
    public boolean existeVoto(long reporteId, long usuarioId) {
        String sql = "SELECT 1 FROM voto WHERE reporte_id = ? AND usuario_id = ? LIMIT 1";
        Connection con = null;
        try {
            con = tm.conexionActual();
            try (PreparedStatement ps = con.prepareStatement(sql)) {
                ps.setLong(1, reporteId);
                ps.setLong(2, usuarioId);
                try (ResultSet rs = ps.executeQuery()) {
                    return rs.next();
                }
            }
        } catch (SQLException e) {
            throw new PersistenciaException("Error al comprobar voto existente", e);
        } finally {
            tm.liberarConexion(con);
        }
    }
}
