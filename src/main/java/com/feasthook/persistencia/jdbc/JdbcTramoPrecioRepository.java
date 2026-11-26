package com.feasthook.persistencia.jdbc;

import com.feasthook.excepcion.PersistenciaException;
import com.feasthook.modelo.TramoPrecio;
import com.feasthook.persistencia.TramoPrecioRepository;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Time;
import java.time.DayOfWeek;
import java.util.ArrayList;
import java.util.List;

public class JdbcTramoPrecioRepository implements TramoPrecioRepository {

    private final TransactionManager tm;

    public JdbcTramoPrecioRepository(TransactionManager tm) {
        this.tm = tm;
    }

    @Override
    public List<TramoPrecio> listarPorLocal(long localId) {
        String sql = "SELECT id, local_id, dia_semana, hora_inicio, hora_fin, precio_entrada, consumiciones_incluidas "
                + "FROM tramo_precio WHERE local_id = ? ORDER BY dia_semana, hora_inicio";
        return consultar(sql, ps -> ps.setLong(1, localId));
    }

    @Override
    public List<TramoPrecio> listarPorLocalYDia(long localId, DayOfWeek dia) {
        String sql = "SELECT id, local_id, dia_semana, hora_inicio, hora_fin, precio_entrada, consumiciones_incluidas "
                + "FROM tramo_precio WHERE local_id = ? AND dia_semana = ? ORDER BY hora_inicio";
        return consultar(sql, ps -> {
            ps.setLong(1, localId);
            ps.setInt(2, dia.getValue());
        });
    }

    @Override
    public TramoPrecio guardar(TramoPrecio tramo) {
        if (tramo.getId() == null) {
            String sql = "INSERT INTO tramo_precio (local_id, dia_semana, hora_inicio, hora_fin, "
                    + "precio_entrada, consumiciones_incluidas) VALUES (?, ?, ?, ?, ?, ?)";
            Connection con = null;
            try {
                con = tm.conexionActual();
                try (PreparedStatement ps = con.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
                    ps.setLong(1, tramo.getLocalId());
                    ps.setInt(2, tramo.getDia().getValue());
                    ps.setTime(3, Time.valueOf(tramo.getInicio()));
                    ps.setTime(4, Time.valueOf(tramo.getFin()));
                    ps.setBigDecimal(5, tramo.getPrecioEntrada());
                    ps.setInt(6, tramo.getConsumicionesIncluidas());
                    ps.executeUpdate();
                    try (ResultSet claves = ps.getGeneratedKeys()) {
                        if (claves.next()) {
                            tramo.setId(claves.getLong(1));
                        }
                    }
                    return tramo;
                }
            } catch (SQLException e) {
                throw new PersistenciaException("Error al guardar el tramo de precio", e);
            } finally {
                tm.liberarConexion(con);
            }
        }

        String sql = "UPDATE tramo_precio SET dia_semana = ?, hora_inicio = ?, hora_fin = ?, "
                + "precio_entrada = ?, consumiciones_incluidas = ? WHERE id = ?";
        Connection con = null;
        try {
            con = tm.conexionActual();
            try (PreparedStatement ps = con.prepareStatement(sql)) {
                ps.setInt(1, tramo.getDia().getValue());
                ps.setTime(2, Time.valueOf(tramo.getInicio()));
                ps.setTime(3, Time.valueOf(tramo.getFin()));
                ps.setBigDecimal(4, tramo.getPrecioEntrada());
                ps.setInt(5, tramo.getConsumicionesIncluidas());
                ps.setLong(6, tramo.getId());
                ps.executeUpdate();
                return tramo;
            }
        } catch (SQLException e) {
            throw new PersistenciaException("Error al actualizar el tramo de precio", e);
        } finally {
            tm.liberarConexion(con);
        }
    }

    @Override
    public void eliminar(long tramoId) {
        String sql = "DELETE FROM tramo_precio WHERE id = ?";
        Connection con = null;
        try {
            con = tm.conexionActual();
            try (PreparedStatement ps = con.prepareStatement(sql)) {
                ps.setLong(1, tramoId);
                ps.executeUpdate();
            }
        } catch (SQLException e) {
            throw new PersistenciaException("Error al eliminar el tramo de precio " + tramoId, e);
        } finally {
            tm.liberarConexion(con);
        }
    }

    private List<TramoPrecio> consultar(String sql, ParametrosSetter setter) {
        List<TramoPrecio> resultado = new ArrayList<>();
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
            throw new PersistenciaException("Error al consultar tramos de precio", e);
        } finally {
            tm.liberarConexion(con);
        }
    }

    private TramoPrecio mapear(ResultSet rs) throws SQLException {
        return new TramoPrecio(
                rs.getLong("id"),
                rs.getLong("local_id"),
                DayOfWeek.of(rs.getInt("dia_semana")),
                rs.getTime("hora_inicio").toLocalTime(),
                rs.getTime("hora_fin").toLocalTime(),
                rs.getBigDecimal("precio_entrada"),
                rs.getInt("consumiciones_incluidas")
        );
    }

    @FunctionalInterface
    private interface ParametrosSetter {
        void aplicar(PreparedStatement ps) throws SQLException;
    }
}
