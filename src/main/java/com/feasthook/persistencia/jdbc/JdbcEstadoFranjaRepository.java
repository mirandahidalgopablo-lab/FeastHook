package com.feasthook.persistencia.jdbc;

import com.feasthook.excepcion.PersistenciaException;
import com.feasthook.modelo.EstadoFranja;
import com.feasthook.persistencia.EstadoFranjaRepository;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.sql.Types;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;

public class JdbcEstadoFranjaRepository implements EstadoFranjaRepository {

    private final TransactionManager tm;

    public JdbcEstadoFranjaRepository(TransactionManager tm) {
        this.tm = tm;
    }

    @Override
    public EstadoFranja guardarOActualizar(EstadoFranja f) {
        String sql = "INSERT INTO estado_franja (local_id, franja_inicio, nivel_aforo, cola_min, "
                + "precio_entrada, precio_copa, fiabilidad, peso_total, n_reportes, simulacion_id) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?) "
                + "ON DUPLICATE KEY UPDATE nivel_aforo = VALUES(nivel_aforo), cola_min = VALUES(cola_min), "
                + "precio_entrada = VALUES(precio_entrada), precio_copa = VALUES(precio_copa), "
                + "fiabilidad = VALUES(fiabilidad), peso_total = VALUES(peso_total), n_reportes = VALUES(n_reportes)";
        Connection con = null;
        try {
            con = tm.conexionActual();
            try (PreparedStatement ps = con.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
                ps.setLong(1, f.getLocalId());
                ps.setTimestamp(2, Timestamp.valueOf(LocalDateTime.ofInstant(f.getFranjaInicio(), ZoneOffset.UTC)));
                if (f.getNivelAforo() == null) {
                    ps.setNull(3, Types.TINYINT);
                } else {
                    ps.setInt(3, f.getNivelAforo());
                }
                if (f.getColaMin() == null) {
                    ps.setNull(4, Types.INTEGER);
                } else {
                    ps.setInt(4, f.getColaMin());
                }
                if (f.getPrecioEntrada() == null) {
                    ps.setNull(5, Types.DECIMAL);
                } else {
                    ps.setBigDecimal(5, f.getPrecioEntrada());
                }
                if (f.getPrecioCopa() == null) {
                    ps.setNull(6, Types.DECIMAL);
                } else {
                    ps.setBigDecimal(6, f.getPrecioCopa());
                }
                ps.setDouble(7, f.getFiabilidad());
                ps.setDouble(8, f.getPesoTotal());
                ps.setInt(9, f.getnReportes());
                if (f.getSimulacionId() == null) {
                    ps.setNull(10, Types.BIGINT);
                } else {
                    ps.setLong(10, f.getSimulacionId());
                }
                ps.executeUpdate();
                try (ResultSet claves = ps.getGeneratedKeys()) {
                    if (claves.next()) {
                        f.setId(claves.getLong(1));
                    }
                }
                return f;
            }
        } catch (SQLException e) {
            throw new PersistenciaException("Error al guardar estado de franja", e);
        } finally {
            tm.liberarConexion(con);
        }
    }

    @Override
    public List<EstadoFranja> listarPorLocal(long localId, Long simulacionId) {
        String sql = simulacionId == null
                ? "SELECT id, local_id, franja_inicio, nivel_aforo, cola_min, precio_entrada, precio_copa, "
                        + "fiabilidad, peso_total, n_reportes, simulacion_id "
                        + "FROM estado_franja WHERE local_id = ? AND simulacion_id IS NULL ORDER BY franja_inicio"
                : "SELECT id, local_id, franja_inicio, nivel_aforo, cola_min, precio_entrada, precio_copa, "
                        + "fiabilidad, peso_total, n_reportes, simulacion_id "
                        + "FROM estado_franja WHERE local_id = ? AND simulacion_id = ? ORDER BY franja_inicio";

        List<EstadoFranja> resultado = new ArrayList<>();
        Connection con = null;
        try {
            con = tm.conexionActual();
            try (PreparedStatement ps = con.prepareStatement(sql)) {
                ps.setLong(1, localId);
                if (simulacionId != null) {
                    ps.setLong(2, simulacionId);
                }
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        resultado.add(mapear(rs));
                    }
                }
            }
            return resultado;
        } catch (SQLException e) {
            throw new PersistenciaException("Error al listar estados de franja", e);
        } finally {
            tm.liberarConexion(con);
        }
    }

    @Override
    public List<EstadoFranja> listarPorSimulacion(long simulacionId) {
        String sql = "SELECT id, local_id, franja_inicio, nivel_aforo, cola_min, precio_entrada, precio_copa, "
                + "fiabilidad, peso_total, n_reportes, simulacion_id "
                + "FROM estado_franja WHERE simulacion_id = ? ORDER BY franja_inicio, local_id";
        List<EstadoFranja> resultado = new ArrayList<>();
        Connection con = null;
        try {
            con = tm.conexionActual();
            try (PreparedStatement ps = con.prepareStatement(sql)) {
                ps.setLong(1, simulacionId);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        resultado.add(mapear(rs));
                    }
                }
            }
            return resultado;
        } catch (SQLException e) {
            throw new PersistenciaException("Error al listar franjas de simulación", e);
        } finally {
            tm.liberarConexion(con);
        }
    }

    private EstadoFranja mapear(ResultSet rs) throws SQLException {
        int aforoRaw = rs.getInt("nivel_aforo");
        Integer nivelAforo = rs.wasNull() ? null : aforoRaw;
        int colaRaw = rs.getInt("cola_min");
        Integer colaMin = rs.wasNull() ? null : colaRaw;
        long simRaw = rs.getLong("simulacion_id");
        Long simId = rs.wasNull() ? null : simRaw;

        return new EstadoFranja(
                rs.getLong("id"),
                rs.getLong("local_id"),
                rs.getTimestamp("franja_inicio").toLocalDateTime().toInstant(ZoneOffset.UTC),
                nivelAforo,
                colaMin,
                rs.getBigDecimal("precio_entrada"),
                rs.getBigDecimal("precio_copa"),
                rs.getDouble("fiabilidad"),
                rs.getDouble("peso_total"),
                rs.getInt("n_reportes"),
                simId
        );
    }
}
