package com.feasthook.persistencia.jdbc;

import com.feasthook.excepcion.PersistenciaException;
import com.feasthook.modelo.Horario;
import com.feasthook.persistencia.HorarioRepository;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Time;
import java.time.DayOfWeek;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class JdbcHorarioRepository implements HorarioRepository {

    private final TransactionManager tm;
    private final JdbcSupport jdbcSupport;

    public JdbcHorarioRepository(TransactionManager tm) {
        this.tm = tm;
        this.jdbcSupport = new JdbcSupport(tm);
    }

    @Override
    public List<Horario> listarTodos() {
        String sql = "SELECT id, local_id, dia_semana, hora_apertura, hora_cierre "
                + "FROM horario ORDER BY local_id, dia_semana";
        return jdbcSupport.consultarLista(sql, ps -> {}, this::mapear, "Error al listar horarios");
    }

    @Override
    public List<Horario> listarPorLocal(long localId) {
        String sql = "SELECT id, local_id, dia_semana, hora_apertura, hora_cierre "
                + "FROM horario WHERE local_id = ? ORDER BY dia_semana";
        List<Horario> resultado = new ArrayList<>();
        Connection con = null;
        try {
            con = tm.conexionActual();
            try (PreparedStatement ps = con.prepareStatement(sql)) {
                ps.setLong(1, localId);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        resultado.add(mapear(rs));
                    }
                }
            }
            return resultado;
        } catch (SQLException e) {
            throw new PersistenciaException("Error al listar horarios del local " + localId, e);
        } finally {
            tm.liberarConexion(con);
        }
    }

    @Override
    public Optional<Horario> buscarPorLocalYDia(long localId, DayOfWeek dia) {
        String sql = "SELECT id, local_id, dia_semana, hora_apertura, hora_cierre "
                + "FROM horario WHERE local_id = ? AND dia_semana = ?";
        Connection con = null;
        try {
            con = tm.conexionActual();
            try (PreparedStatement ps = con.prepareStatement(sql)) {
                ps.setLong(1, localId);
                ps.setInt(2, dia.getValue());
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        return Optional.of(mapear(rs));
                    }
                    return Optional.empty();
                }
            }
        } catch (SQLException e) {
            throw new PersistenciaException("Error al buscar horario del local " + localId, e);
        } finally {
            tm.liberarConexion(con);
        }
    }

    @Override
    public Horario guardarOActualizar(Horario horario) {
        Optional<Horario> existente = buscarPorLocalYDia(horario.getLocalId(), horario.getDia());
        if (existente.isPresent()) {
            String sql = "UPDATE horario SET hora_apertura = ?, hora_cierre = ? WHERE id = ?";
            Connection con = null;
            try {
                con = tm.conexionActual();
                try (PreparedStatement ps = con.prepareStatement(sql)) {
                    ps.setTime(1, Time.valueOf(horario.getApertura()));
                    ps.setTime(2, Time.valueOf(horario.getCierre()));
                    ps.setLong(3, existente.get().getId());
                    ps.executeUpdate();
                    horario.setId(existente.get().getId());
                    return horario;
                }
            } catch (SQLException e) {
                throw new PersistenciaException("Error al actualizar horario", e);
            } finally {
                tm.liberarConexion(con);
            }
        }

        String sql = "INSERT INTO horario (local_id, dia_semana, hora_apertura, hora_cierre) VALUES (?, ?, ?, ?)";
        Connection con = null;
        try {
            con = tm.conexionActual();
            try (PreparedStatement ps = con.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
                ps.setLong(1, horario.getLocalId());
                ps.setInt(2, horario.getDia().getValue());
                ps.setTime(3, Time.valueOf(horario.getApertura()));
                ps.setTime(4, Time.valueOf(horario.getCierre()));
                ps.executeUpdate();
                try (ResultSet claves = ps.getGeneratedKeys()) {
                    if (claves.next()) {
                        horario.setId(claves.getLong(1));
                    }
                }
                return horario;
            }
        } catch (SQLException e) {
            throw new PersistenciaException("Error al guardar horario", e);
        } finally {
            tm.liberarConexion(con);
        }
    }

    @Override
    public void eliminarPorLocalYDia(long localId, DayOfWeek dia) {
        String sql = "DELETE FROM horario WHERE local_id = ? AND dia_semana = ?";
        Connection con = null;
        try {
            con = tm.conexionActual();
            try (PreparedStatement ps = con.prepareStatement(sql)) {
                ps.setLong(1, localId);
                ps.setInt(2, dia.getValue());
                ps.executeUpdate();
            }
        } catch (SQLException e) {
            throw new PersistenciaException("Error al eliminar horario", e);
        } finally {
            tm.liberarConexion(con);
        }
    }

    private Horario mapear(ResultSet rs) throws SQLException {
        return new Horario(
                rs.getLong("id"),
                rs.getLong("local_id"),
                DayOfWeek.of(rs.getInt("dia_semana")),
                rs.getTime("hora_apertura").toLocalTime(),
                rs.getTime("hora_cierre").toLocalTime()
        );
    }
}
