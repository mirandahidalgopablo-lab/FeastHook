package com.feasthook.persistencia.jdbc;

import com.feasthook.excepcion.PersistenciaException;
import com.feasthook.modelo.EventoNoche;
import com.feasthook.persistencia.EventoRepository;

import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

public class JdbcEventoRepository implements EventoRepository {

    private final TransactionManager tm;

    public JdbcEventoRepository(TransactionManager tm) {
        this.tm = tm;
    }

    @Override
    public List<EventoNoche> listarPorLocalYFecha(long localId, LocalDate nocheOperativa) {
        String sql = "SELECT id, local_id, noche_operativa, titulo, descripcion "
                + "FROM evento_noche WHERE local_id = ? AND noche_operativa = ? ORDER BY id";
        return consultar(sql, ps -> {
            ps.setLong(1, localId);
            ps.setDate(2, Date.valueOf(nocheOperativa));
        });
    }

    @Override
    public List<EventoNoche> listarPorLocal(long localId) {
        String sql = "SELECT id, local_id, noche_operativa, titulo, descripcion "
                + "FROM evento_noche WHERE local_id = ? ORDER BY noche_operativa DESC";
        return consultar(sql, ps -> ps.setLong(1, localId));
    }

    @Override
    public EventoNoche guardar(EventoNoche evento) {
        String sql = "INSERT INTO evento_noche (local_id, noche_operativa, titulo, descripcion) VALUES (?, ?, ?, ?)";
        Connection con = null;
        try {
            con = tm.conexionActual();
            try (PreparedStatement ps = con.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
                ps.setLong(1, evento.getLocalId());
                ps.setDate(2, Date.valueOf(evento.getNocheOperativa()));
                ps.setString(3, evento.getTitulo());
                if (evento.getDescripcion() == null) {
                    ps.setNull(4, Types.VARCHAR);
                } else {
                    ps.setString(4, evento.getDescripcion());
                }
                ps.executeUpdate();
                try (ResultSet claves = ps.getGeneratedKeys()) {
                    if (claves.next()) {
                        evento.setId(claves.getLong(1));
                    }
                }
                return evento;
            }
        } catch (SQLException e) {
            throw new PersistenciaException("Error al guardar evento de noche", e);
        } finally {
            tm.liberarConexion(con);
        }
    }

    @Override
    public void eliminar(long eventoId) {
        String sql = "DELETE FROM evento_noche WHERE id = ?";
        Connection con = null;
        try {
            con = tm.conexionActual();
            try (PreparedStatement ps = con.prepareStatement(sql)) {
                ps.setLong(1, eventoId);
                ps.executeUpdate();
            }
        } catch (SQLException e) {
            throw new PersistenciaException("Error al eliminar evento " + eventoId, e);
        } finally {
            tm.liberarConexion(con);
        }
    }

    private List<EventoNoche> consultar(String sql, ParametrosSetter setter) {
        List<EventoNoche> resultado = new ArrayList<>();
        Connection con = null;
        try {
            con = tm.conexionActual();
            try (PreparedStatement ps = con.prepareStatement(sql)) {
                setter.aplicar(ps);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        resultado.add(new EventoNoche(
                                rs.getLong("id"),
                                rs.getLong("local_id"),
                                rs.getDate("noche_operativa").toLocalDate(),
                                rs.getString("titulo"),
                                rs.getString("descripcion")
                        ));
                    }
                }
            }
            return resultado;
        } catch (SQLException e) {
            throw new PersistenciaException("Error al consultar eventos", e);
        } finally {
            tm.liberarConexion(con);
        }
    }

    @FunctionalInterface
    private interface ParametrosSetter {
        void aplicar(PreparedStatement ps) throws SQLException;
    }
}
