package com.feasthook.persistencia.jdbc;

import com.feasthook.excepcion.PersistenciaException;
import com.feasthook.modelo.EstadoSimulacion;
import com.feasthook.modelo.Simulacion;
import com.feasthook.persistencia.SimulacionRepository;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.sql.Types;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class JdbcSimulacionRepository implements SimulacionRepository {

    private final TransactionManager tm;

    public JdbcSimulacionRepository(TransactionManager tm) {
        this.tm = tm;
    }

    @Override
    public Optional<Simulacion> buscarPorId(Long id) {
        String sql = "SELECT id, admin_id, semilla, parametros, inicio, fin, estado, "
                + "error_medio_aforo, pct_franjas_correctas FROM simulacion WHERE id = ?";
        Connection con = null;
        try {
            con = tm.conexionActual();
            try (PreparedStatement ps = con.prepareStatement(sql)) {
                ps.setLong(1, id);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        return Optional.of(mapear(rs));
                    }
                    return Optional.empty();
                }
            }
        } catch (SQLException e) {
            throw new PersistenciaException("Error al buscar simulación " + id, e);
        } finally {
            tm.liberarConexion(con);
        }
    }

    @Override
    public Simulacion guardar(Simulacion s) {
        String sql = "INSERT INTO simulacion (admin_id, semilla, parametros, inicio, fin, estado, "
                + "error_medio_aforo, pct_franjas_correctas) VALUES (?, ?, ?, ?, ?, ?, ?, ?)";
        Connection con = null;
        try {
            con = tm.conexionActual();
            try (PreparedStatement ps = con.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
                ps.setLong(1, s.getAdminId());
                ps.setLong(2, s.getSemilla());
                ps.setString(3, s.getParametrosJson());
                ps.setTimestamp(4, aUtc(s.getInicio()));
                if (s.getFin() == null) {
                    ps.setNull(5, Types.TIMESTAMP);
                } else {
                    ps.setTimestamp(5, aUtc(s.getFin()));
                }
                ps.setString(6, s.getEstado().name());
                if (s.getErrorMedioAforo() == null) {
                    ps.setNull(7, Types.DECIMAL);
                } else {
                    ps.setBigDecimal(7, s.getErrorMedioAforo());
                }
                if (s.getPctFranjasCorrectas() == null) {
                    ps.setNull(8, Types.DECIMAL);
                } else {
                    ps.setBigDecimal(8, s.getPctFranjasCorrectas());
                }
                ps.executeUpdate();
                try (ResultSet claves = ps.getGeneratedKeys()) {
                    if (claves.next()) {
                        s.setId(claves.getLong(1));
                    }
                }
                return s;
            }
        } catch (SQLException e) {
            throw new PersistenciaException("Error al guardar simulación", e);
        } finally {
            tm.liberarConexion(con);
        }
    }

    @Override
    public void actualizarResultado(long simulacionId, Instant fin, EstadoSimulacion estado,
                                    BigDecimal errorMedioAforo, BigDecimal pctFranjasCorrectas) {
        String sql = "UPDATE simulacion SET fin = ?, estado = ?, error_medio_aforo = ?, pct_franjas_correctas = ? "
                + "WHERE id = ?";
        Connection con = null;
        try {
            con = tm.conexionActual();
            try (PreparedStatement ps = con.prepareStatement(sql)) {
                ps.setTimestamp(1, aUtc(fin));
                ps.setString(2, estado.name());
                ps.setBigDecimal(3, errorMedioAforo);
                ps.setBigDecimal(4, pctFranjasCorrectas);
                ps.setLong(5, simulacionId);
                ps.executeUpdate();
            }
        } catch (SQLException e) {
            throw new PersistenciaException("Error al actualizar resultado de simulación", e);
        } finally {
            tm.liberarConexion(con);
        }
    }

    @Override
    public List<Simulacion> listarTodas() {
        String sql = "SELECT id, admin_id, semilla, parametros, inicio, fin, estado, "
                + "error_medio_aforo, pct_franjas_correctas FROM simulacion ORDER BY inicio DESC";
        List<Simulacion> resultado = new ArrayList<>();
        Connection con = null;
        try {
            con = tm.conexionActual();
            try (PreparedStatement ps = con.prepareStatement(sql);
                 ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    resultado.add(mapear(rs));
                }
            }
            return resultado;
        } catch (SQLException e) {
            throw new PersistenciaException("Error al listar simulaciones", e);
        } finally {
            tm.liberarConexion(con);
        }
    }

    private Simulacion mapear(ResultSet rs) throws SQLException {
        Timestamp finTs = rs.getTimestamp("fin");
        Instant fin = finTs != null ? finTs.toLocalDateTime().toInstant(ZoneOffset.UTC) : null;
        return new Simulacion(
                rs.getLong("id"),
                rs.getLong("admin_id"),
                rs.getLong("semilla"),
                rs.getString("parametros"),
                rs.getTimestamp("inicio").toLocalDateTime().toInstant(ZoneOffset.UTC),
                fin,
                EstadoSimulacion.valueOf(rs.getString("estado")),
                rs.getBigDecimal("error_medio_aforo"),
                rs.getBigDecimal("pct_franjas_correctas")
        );
    }

    private static Timestamp aUtc(Instant instante) {
        return Timestamp.valueOf(LocalDateTime.ofInstant(instante, ZoneOffset.UTC));
    }
}
