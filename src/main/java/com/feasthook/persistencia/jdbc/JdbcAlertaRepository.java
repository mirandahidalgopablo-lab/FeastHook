package com.feasthook.persistencia.jdbc;

import com.feasthook.excepcion.PersistenciaException;
import com.feasthook.modelo.Alerta;
import com.feasthook.modelo.TipoAlerta;
import com.feasthook.persistencia.AlertaRepository;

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

public class JdbcAlertaRepository implements AlertaRepository {

    private final TransactionManager tm;

    public JdbcAlertaRepository(TransactionManager tm) {
        this.tm = tm;
    }

    @Override
    public Optional<Alerta> buscarActiva(long localId, TipoAlerta tipo) {
        String sql = "SELECT id, local_id, tipo, inicio, fin, valor_detectado "
                + "FROM alerta WHERE local_id = ? AND tipo = ? AND fin IS NULL LIMIT 1";
        Connection con = null;
        try {
            con = tm.conexionActual();
            try (PreparedStatement ps = con.prepareStatement(sql)) {
                ps.setLong(1, localId);
                ps.setString(2, tipo.name());
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        return Optional.of(mapear(rs));
                    }
                    return Optional.empty();
                }
            }
        } catch (SQLException e) {
            throw new PersistenciaException("Error al buscar alerta activa", e);
        } finally {
            tm.liberarConexion(con);
        }
    }

    @Override
    public Optional<Alerta> buscarPorId(long alertaId) {
        String sql = "SELECT id, local_id, tipo, inicio, fin, valor_detectado FROM alerta WHERE id = ?";
        Connection con = null;
        try {
            con = tm.conexionActual();
            try (PreparedStatement ps = con.prepareStatement(sql)) {
                ps.setLong(1, alertaId);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        return Optional.of(mapear(rs));
                    }
                    return Optional.empty();
                }
            }
        } catch (SQLException e) {
            throw new PersistenciaException("Error al buscar alerta " + alertaId, e);
        } finally {
            tm.liberarConexion(con);
        }
    }

    @Override
    public Alerta guardar(Alerta alerta) {
        String sql = "INSERT INTO alerta (local_id, tipo, inicio, fin, valor_detectado) VALUES (?, ?, ?, ?, ?)";
        Connection con = null;
        try {
            con = tm.conexionActual();
            try (PreparedStatement ps = con.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
                ps.setLong(1, alerta.getLocalId());
                ps.setString(2, alerta.getTipo().name());
                ps.setTimestamp(3, aUtc(alerta.getInicio()));
                if (alerta.getFin() == null) {
                    ps.setNull(4, Types.TIMESTAMP);
                } else {
                    ps.setTimestamp(4, aUtc(alerta.getFin()));
                }
                if (alerta.getValorDetectado() == null) {
                    ps.setNull(5, Types.VARCHAR);
                } else {
                    ps.setString(5, alerta.getValorDetectado());
                }
                ps.executeUpdate();
                try (ResultSet claves = ps.getGeneratedKeys()) {
                    if (claves.next()) {
                        alerta.setId(claves.getLong(1));
                    }
                }
                return alerta;
            }
        } catch (SQLException e) {
            throw new PersistenciaException("Error al guardar alerta", e);
        } finally {
            tm.liberarConexion(con);
        }
    }

    @Override
    public void cerrar(long alertaId, Instant fin) {
        String sql = "UPDATE alerta SET fin = ? WHERE id = ?";
        Connection con = null;
        try {
            con = tm.conexionActual();
            try (PreparedStatement ps = con.prepareStatement(sql)) {
                ps.setTimestamp(1, aUtc(fin));
                ps.setLong(2, alertaId);
                ps.executeUpdate();
            }
        } catch (SQLException e) {
            throw new PersistenciaException("Error al cerrar alerta " + alertaId, e);
        } finally {
            tm.liberarConexion(con);
        }
    }

    @Override
    public List<Alerta> listarActivasPorLocal(long localId) {
        String sql = "SELECT id, local_id, tipo, inicio, fin, valor_detectado "
                + "FROM alerta WHERE local_id = ? AND fin IS NULL ORDER BY inicio DESC";
        List<Alerta> resultado = new ArrayList<>();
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
            throw new PersistenciaException("Error al listar alertas del local " + localId, e);
        } finally {
            tm.liberarConexion(con);
        }
    }

    private Alerta mapear(ResultSet rs) throws SQLException {
        Timestamp finTs = rs.getTimestamp("fin");
        Instant fin = finTs != null ? finTs.toLocalDateTime().toInstant(ZoneOffset.UTC) : null;
        return new Alerta(
                rs.getLong("id"),
                rs.getLong("local_id"),
                TipoAlerta.valueOf(rs.getString("tipo")),
                rs.getTimestamp("inicio").toLocalDateTime().toInstant(ZoneOffset.UTC),
                fin,
                rs.getString("valor_detectado")
        );
    }

    private static Timestamp aUtc(Instant instante) {
        return Timestamp.valueOf(LocalDateTime.ofInstant(instante, ZoneOffset.UTC));
    }
}
