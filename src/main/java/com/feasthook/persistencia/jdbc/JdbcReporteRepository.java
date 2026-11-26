package com.feasthook.persistencia.jdbc;

import com.feasthook.excepcion.PersistenciaException;
import com.feasthook.modelo.EstadoReporte;
import com.feasthook.modelo.Reporte;
import com.feasthook.persistencia.ReporteRepository;

import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.sql.Types;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class JdbcReporteRepository implements ReporteRepository {

    private static final String COLUMNAS =
            "id, usuario_id, local_id, instante, noche_operativa, nivel_aforo, cola_min, "
                    + "precio_entrada, precio_copa, distancia_m, estado, simulacion_id, es_malicioso";

    private final TransactionManager tm;

    public JdbcReporteRepository(TransactionManager tm) {
        this.tm = tm;
    }

    @Override
    public Optional<Reporte> buscarPorId(Long id) {
        String sql = "SELECT " + COLUMNAS + " FROM reporte WHERE id = ?";
        List<Reporte> lista = consultar(sql, ps -> ps.setLong(1, id));
        return lista.isEmpty() ? Optional.empty() : Optional.of(lista.get(0));
    }

    @Override
    public Optional<Reporte> bloquearParaResolver(long reporteId) {
        String sql = "SELECT " + COLUMNAS + " FROM reporte WHERE id = ? FOR UPDATE";
        List<Reporte> lista = consultar(sql, ps -> ps.setLong(1, reporteId));
        return lista.isEmpty() ? Optional.empty() : Optional.of(lista.get(0));
    }

    @Override
    public List<Reporte> recientesDeLocal(long localId, Instant desde) {
        String sql = "SELECT " + COLUMNAS + " FROM reporte WHERE local_id = ? AND instante >= ? ORDER BY instante DESC";
        return consultar(sql, ps -> {
            ps.setLong(1, localId);
            ps.setTimestamp(2, aUtc(desde));
        });
    }

    @Override
    public List<Reporte> recientesDeLocalEnNoche(long localId, LocalDate nocheOperativa, Instant desde) {
        String sql = "SELECT " + COLUMNAS + " FROM reporte "
                + "WHERE local_id = ? AND noche_operativa = ? AND instante >= ? ORDER BY instante DESC";
        return consultar(sql, ps -> {
            ps.setLong(1, localId);
            ps.setDate(2, Date.valueOf(nocheOperativa));
            ps.setTimestamp(3, aUtc(desde));
        });
    }

    @Override
    public Optional<Reporte> ultimoDeUsuario(long usuarioId) {
        String sql = "SELECT " + COLUMNAS + " FROM reporte WHERE usuario_id = ? ORDER BY instante DESC LIMIT 1";
        List<Reporte> lista = consultar(sql, ps -> ps.setLong(1, usuarioId));
        return lista.isEmpty() ? Optional.empty() : Optional.of(lista.get(0));
    }

    @Override
    public Optional<Reporte> ultimoDeUsuarioEnLocal(long usuarioId, long localId) {
        String sql = "SELECT " + COLUMNAS + " FROM reporte "
                + "WHERE usuario_id = ? AND local_id = ? ORDER BY instante DESC LIMIT 1";
        List<Reporte> lista = consultar(sql, ps -> {
            ps.setLong(1, usuarioId);
            ps.setLong(2, localId);
        });
        return lista.isEmpty() ? Optional.empty() : Optional.of(lista.get(0));
    }

    @Override
    public List<Reporte> listarPorUsuario(long usuarioId) {
        String sql = "SELECT " + COLUMNAS + " FROM reporte WHERE usuario_id = ? ORDER BY instante DESC";
        return consultar(sql, ps -> ps.setLong(1, usuarioId));
    }

    @Override
    public List<Reporte> listarSospechosos() {
        String sql = "SELECT " + COLUMNAS + " FROM reporte WHERE estado = 'SOSPECHOSO' ORDER BY instante DESC";
        return consultar(sql, ps -> {});
    }

    @Override
    public List<Reporte> listarPorEstadoYAntesDe(EstadoReporte estado, Instant antesDe) {
        String sql = "SELECT " + COLUMNAS + " FROM reporte WHERE estado = ? AND instante < ?";
        return consultar(sql, ps -> {
            ps.setString(1, estado.name());
            ps.setTimestamp(2, aUtc(antesDe));
        });
    }

    @Override
    public void actualizarEstado(long reporteId, EstadoReporte nuevoEstado) {
        String sql = "UPDATE reporte SET estado = ? WHERE id = ?";
        Connection con = null;
        try {
            con = tm.conexionActual();
            try (PreparedStatement ps = con.prepareStatement(sql)) {
                ps.setString(1, nuevoEstado.name());
                ps.setLong(2, reporteId);
                ps.executeUpdate();
            }
        } catch (SQLException e) {
            throw new PersistenciaException("Error al actualizar el estado del reporte " + reporteId, e);
        } finally {
            tm.liberarConexion(con);
        }
    }

    @Override
    public Reporte guardar(Reporte r) {
        if (r.getId() != null) {
            actualizarEstado(r.getId(), r.getEstado());
            return r;
        }
        String sql = "INSERT INTO reporte (usuario_id, local_id, instante, noche_operativa, nivel_aforo, "
                + "cola_min, precio_entrada, precio_copa, distancia_m, estado, simulacion_id, es_malicioso) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
        Connection con = null;
        try {
            con = tm.conexionActual();
            try (PreparedStatement ps = con.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
                ps.setLong(1, r.getUsuarioId());
                ps.setLong(2, r.getLocalId());
                ps.setTimestamp(3, aUtc(r.getInstante()));
                ps.setDate(4, Date.valueOf(r.getNocheOperativa()));
                if (r.getNivelAforo() == null) {
                    ps.setNull(5, Types.TINYINT);
                } else {
                    ps.setInt(5, r.getNivelAforo());
                }
                if (r.getColaMin() == null) {
                    ps.setNull(6, Types.INTEGER);
                } else {
                    ps.setInt(6, r.getColaMin());
                }
                if (r.getPrecioEntrada() == null) {
                    ps.setNull(7, Types.DECIMAL);
                } else {
                    ps.setBigDecimal(7, r.getPrecioEntrada());
                }
                if (r.getPrecioCopa() == null) {
                    ps.setNull(8, Types.DECIMAL);
                } else {
                    ps.setBigDecimal(8, r.getPrecioCopa());
                }
                ps.setDouble(9, r.getDistanciaM());
                ps.setString(10, r.getEstado().name());
                if (r.getSimulacionId() == null) {
                    ps.setNull(11, Types.BIGINT);
                } else {
                    ps.setLong(11, r.getSimulacionId());
                }
                if (r.getEsMalicioso() == null) {
                    ps.setNull(12, Types.BOOLEAN);
                } else {
                    ps.setBoolean(12, r.getEsMalicioso());
                }
                ps.executeUpdate();
                try (ResultSet claves = ps.getGeneratedKeys()) {
                    if (claves.next()) {
                        r.setId(claves.getLong(1));
                    }
                }
                return r;
            }
        } catch (SQLException e) {
            throw new PersistenciaException("Error al guardar reporte", e);
        } finally {
            tm.liberarConexion(con);
        }
    }

    private List<Reporte> consultar(String sql, ParametrosSetter setter) {
        List<Reporte> resultado = new ArrayList<>();
        Connection con = null;
        try {
            con = tm.conexionActual();
            try (PreparedStatement ps = con.prepareStatement(sql)) {
                setter.aplicar(ps);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        resultado.add(mapear(rs));
                    }
                }
            }
            return resultado;
        } catch (SQLException e) {
            throw new PersistenciaException("Error al consultar reportes", e);
        } finally {
            tm.liberarConexion(con);
        }
    }

    private Reporte mapear(ResultSet rs) throws SQLException {
        int aforoRaw = rs.getInt("nivel_aforo");
        Integer nivelAforo = rs.wasNull() ? null : aforoRaw;
        int colaRaw = rs.getInt("cola_min");
        Integer colaMin = rs.wasNull() ? null : colaRaw;
        long simRaw = rs.getLong("simulacion_id");
        Long simulacionId = rs.wasNull() ? null : simRaw;
        boolean malRaw = rs.getBoolean("es_malicioso");
        Boolean esMalicioso = rs.wasNull() ? null : malRaw;

        return new Reporte(
                rs.getLong("id"),
                rs.getLong("usuario_id"),
                rs.getLong("local_id"),
                desdeUtc(rs.getTimestamp("instante")),
                rs.getDate("noche_operativa").toLocalDate(),
                nivelAforo,
                colaMin,
                rs.getBigDecimal("precio_entrada"),
                rs.getBigDecimal("precio_copa"),
                rs.getDouble("distancia_m"),
                EstadoReporte.valueOf(rs.getString("estado")),
                simulacionId,
                esMalicioso
        );
    }

    private static Timestamp aUtc(Instant instante) {
        return Timestamp.valueOf(LocalDateTime.ofInstant(instante, ZoneOffset.UTC));
    }

    private static Instant desdeUtc(Timestamp ts) {
        return ts.toLocalDateTime().toInstant(ZoneOffset.UTC);
    }

    @FunctionalInterface
    private interface ParametrosSetter {
        void aplicar(PreparedStatement ps) throws SQLException;
    }
}
