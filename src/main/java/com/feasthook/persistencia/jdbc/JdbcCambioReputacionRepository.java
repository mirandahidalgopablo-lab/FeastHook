package com.feasthook.persistencia.jdbc;

import com.feasthook.excepcion.PersistenciaException;
import com.feasthook.modelo.CambioReputacion;
import com.feasthook.persistencia.CambioReputacionRepository;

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

public class JdbcCambioReputacionRepository implements CambioReputacionRepository {

    private final TransactionManager tm;

    public JdbcCambioReputacionRepository(TransactionManager tm) {
        this.tm = tm;
    }

    @Override
    public CambioReputacion guardar(CambioReputacion cambio) {
        String sql = "INSERT INTO cambio_reputacion (usuario_id, reporte_id, delta, valor_resultante, motivo, instante) "
                + "VALUES (?, ?, ?, ?, ?, ?)";
        Connection con = null;
        try {
            con = tm.conexionActual();
            try (PreparedStatement ps = con.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
                ps.setLong(1, cambio.getUsuarioId());
                ps.setLong(2, cambio.getReporteId());
                ps.setBigDecimal(3, cambio.getDelta());
                ps.setBigDecimal(4, cambio.getValorResultante());
                ps.setString(5, cambio.getMotivo());
                ps.setTimestamp(6, Timestamp.valueOf(LocalDateTime.ofInstant(cambio.getInstante(), ZoneOffset.UTC)));
                ps.executeUpdate();
                try (ResultSet claves = ps.getGeneratedKeys()) {
                    if (claves.next()) {
                        cambio.setId(claves.getLong(1));
                    }
                }
                return cambio;
            }
        } catch (SQLException e) {
            throw new PersistenciaException("Error al guardar cambio de reputación", e);
        } finally {
            tm.liberarConexion(con);
        }
    }

    @Override
    public List<CambioReputacion> listarPorUsuario(long usuarioId) {
        String sql = "SELECT id, usuario_id, reporte_id, delta, valor_resultante, motivo, instante "
                + "FROM cambio_reputacion WHERE usuario_id = ? ORDER BY instante DESC";
        List<CambioReputacion> resultado = new ArrayList<>();
        Connection con = null;
        try {
            con = tm.conexionActual();
            try (PreparedStatement ps = con.prepareStatement(sql)) {
                ps.setLong(1, usuarioId);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        resultado.add(new CambioReputacion(
                                rs.getLong("id"),
                                rs.getLong("usuario_id"),
                                rs.getLong("reporte_id"),
                                rs.getBigDecimal("delta"),
                                rs.getBigDecimal("valor_resultante"),
                                rs.getString("motivo"),
                                rs.getTimestamp("instante").toLocalDateTime().toInstant(ZoneOffset.UTC)
                        ));
                    }
                }
            }
            return resultado;
        } catch (SQLException e) {
            throw new PersistenciaException("Error al consultar historial de reputación", e);
        } finally {
            tm.liberarConexion(con);
        }
    }
}
