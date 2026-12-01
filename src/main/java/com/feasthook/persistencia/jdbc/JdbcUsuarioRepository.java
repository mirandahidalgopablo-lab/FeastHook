package com.feasthook.persistencia.jdbc;

import com.feasthook.excepcion.PersistenciaException;
import com.feasthook.modelo.EstadoCuenta;
import com.feasthook.modelo.PerfilSimulado;
import com.feasthook.modelo.Reputacion;
import com.feasthook.modelo.Rol;
import com.feasthook.modelo.Usuario;
import com.feasthook.persistencia.UsuarioRepository;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.sql.Types;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public class JdbcUsuarioRepository implements UsuarioRepository {

    private static final String COLUMNAS =
            "id, alias, email, password_hash, rol, reputacion, estado_cuenta, "
                    + "motivo_suspension, es_simulado, perfil_simulado, fecha_alta";

    private final TransactionManager tm;
    private final JdbcSupport jdbcSupport;

    public JdbcUsuarioRepository(TransactionManager tm) {
        this.tm = tm;
        this.jdbcSupport = new JdbcSupport(tm);
    }

    @Override
    public Optional<Usuario> buscarPorId(Long id) {
        String sql = "SELECT " + COLUMNAS + " FROM usuario WHERE id = ?";
        return buscarUno(sql, ps -> ps.setLong(1, id));
    }

    @Override
    public Optional<Usuario> buscarPorEmail(String email) {
        String sql = "SELECT " + COLUMNAS + " FROM usuario WHERE email = ?";
        return buscarUno(sql, ps -> ps.setString(1, email));
    }

    @Override
    public Optional<Usuario> buscarPorAlias(String alias) {
        String sql = "SELECT " + COLUMNAS + " FROM usuario WHERE alias = ?";
        return buscarUno(sql, ps -> ps.setString(1, alias));
    }

    @Override
    public List<Usuario> listarTodos() {
        String sql = "SELECT " + COLUMNAS + " FROM usuario WHERE es_simulado = FALSE ORDER BY id";
        return listarVarios(sql, ps -> {});
    }

    @Override
    public List<Usuario> listarPorEstado(EstadoCuenta estado) {
        String sql = "SELECT " + COLUMNAS + " FROM usuario WHERE estado_cuenta = ? ORDER BY id";
        return listarVarios(sql, ps -> ps.setString(1, estado.name()));
    }

    @Override
    public Map<Long, Reputacion> reputacionesPorIds(Collection<Long> usuarioIds) {
        if (usuarioIds == null || usuarioIds.isEmpty()) {
            return Collections.emptyMap();
        }
        List<Long> idsUnicos = new ArrayList<>(new LinkedHashSet<>(usuarioIds));
        idsUnicos.removeIf(id -> id == null);
        if (idsUnicos.isEmpty()) {
            return Collections.emptyMap();
        }
        String placeholders = String.join(", ", Collections.nCopies(idsUnicos.size(), "?"));
        String sql = "SELECT id, reputacion FROM usuario WHERE id IN (" + placeholders + ")";
        List<EntradaReputacion> filas = jdbcSupport.consultarLista(
                sql,
                ps -> {
                    for (int i = 0; i < idsUnicos.size(); i++) {
                        ps.setLong(i + 1, idsUnicos.get(i));
                    }
                },
                rs -> new EntradaReputacion(rs.getLong("id"), new Reputacion(rs.getBigDecimal("reputacion"))),
                "Error al cargar reputaciones en lote"
        );
        Map<Long, Reputacion> resultado = new HashMap<>(filas.size());
        for (EntradaReputacion fila : filas) {
            resultado.put(fila.id(), fila.reputacion());
        }
        return resultado;
    }

    @Override
    public Usuario guardar(Usuario usuario) {
        if (usuario.getId() == null) {
            return insertar(usuario);
        }
        return actualizar(usuario);
    }

    @Override
    public void actualizarReputacion(long usuarioId, Reputacion nuevaReputacion) {
        String sql = "UPDATE usuario SET reputacion = ? WHERE id = ?";
        Connection con = null;
        try {
            con = tm.conexionActual();
            try (PreparedStatement ps = con.prepareStatement(sql)) {
                ps.setBigDecimal(1, nuevaReputacion.valor());
                ps.setLong(2, usuarioId);
                ps.executeUpdate();
            }
        } catch (SQLException e) {
            throw new PersistenciaException("Error al actualizar la reputación del usuario " + usuarioId, e);
        } finally {
            tm.liberarConexion(con);
        }
    }

    @Override
    public void actualizarEstado(long usuarioId, EstadoCuenta estado, String motivoSuspension) {
        String sql = "UPDATE usuario SET estado_cuenta = ?, motivo_suspension = ? WHERE id = ?";
        Connection con = null;
        try {
            con = tm.conexionActual();
            try (PreparedStatement ps = con.prepareStatement(sql)) {
                ps.setString(1, estado.name());
                if (motivoSuspension == null) {
                    ps.setNull(2, Types.VARCHAR);
                } else {
                    ps.setString(2, motivoSuspension);
                }
                ps.setLong(3, usuarioId);
                ps.executeUpdate();
            }
        } catch (SQLException e) {
            throw new PersistenciaException("Error al actualizar el estado del usuario " + usuarioId, e);
        } finally {
            tm.liberarConexion(con);
        }
    }

    private Usuario insertar(Usuario u) {
        String sql = "INSERT INTO usuario (alias, email, password_hash, rol, reputacion, estado_cuenta, "
                + "motivo_suspension, es_simulado, perfil_simulado, fecha_alta) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
        Connection con = null;
        try {
            con = tm.conexionActual();
            try (PreparedStatement ps = con.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
                ps.setString(1, u.getAlias());
                ps.setString(2, u.getEmail());
                ps.setString(3, u.getPasswordHash());
                ps.setString(4, u.getRol().name());
                ps.setBigDecimal(5, u.getReputacion().valor());
                ps.setString(6, u.getEstado().name());
                if (u.getMotivoSuspension() == null) {
                    ps.setNull(7, Types.VARCHAR);
                } else {
                    ps.setString(7, u.getMotivoSuspension());
                }
                ps.setBoolean(8, u.isEsSimulado());
                if (u.getPerfilSimulado() == null) {
                    ps.setNull(9, Types.VARCHAR);
                } else {
                    ps.setString(9, u.getPerfilSimulado().name());
                }
                Instant fecha = u.getFechaAlta() != null ? u.getFechaAlta() : Instant.now();
                u.setFechaAlta(fecha);
                ps.setTimestamp(10, JdbcSupport.aUtc(fecha));
                ps.executeUpdate();

                try (ResultSet claves = ps.getGeneratedKeys()) {
                    if (claves.next()) {
                        u.setId(claves.getLong(1));
                    }
                }
                return u;
            }
        } catch (SQLException e) {
            throw new PersistenciaException("Error al guardar el usuario " + u.getAlias(), e);
        } finally {
            tm.liberarConexion(con);
        }
    }

    private Usuario actualizar(Usuario u) {
        String sql = "UPDATE usuario SET alias = ?, email = ?, password_hash = ?, rol = ?, "
                + "reputacion = ?, estado_cuenta = ?, motivo_suspension = ? WHERE id = ?";
        Connection con = null;
        try {
            con = tm.conexionActual();
            try (PreparedStatement ps = con.prepareStatement(sql)) {
                ps.setString(1, u.getAlias());
                ps.setString(2, u.getEmail());
                ps.setString(3, u.getPasswordHash());
                ps.setString(4, u.getRol().name());
                ps.setBigDecimal(5, u.getReputacion().valor());
                ps.setString(6, u.getEstado().name());
                if (u.getMotivoSuspension() == null) {
                    ps.setNull(7, Types.VARCHAR);
                } else {
                    ps.setString(7, u.getMotivoSuspension());
                }
                ps.setLong(8, u.getId());
                ps.executeUpdate();
                return u;
            }
        } catch (SQLException e) {
            throw new PersistenciaException("Error al actualizar el usuario " + u.getId(), e);
        } finally {
            tm.liberarConexion(con);
        }
    }

    private Optional<Usuario> buscarUno(String sql, JdbcSupport.ParametrosSetter setter) {
        return jdbcSupport.buscarUno(sql, setter, this::mapear, "Error al consultar usuarios");
    }

    private List<Usuario> listarVarios(String sql, JdbcSupport.ParametrosSetter setter) {
        return jdbcSupport.consultarLista(sql, setter, this::mapear, "Error al consultar usuarios");
    }

    private Usuario mapear(ResultSet rs) throws SQLException {
        String perfilStr = rs.getString("perfil_simulado");
        PerfilSimulado perfil = perfilStr != null ? PerfilSimulado.valueOf(perfilStr) : null;
        Timestamp fechaTs = rs.getTimestamp("fecha_alta");
        Instant fechaAlta = fechaTs != null ? JdbcSupport.desdeUtc(fechaTs) : null;

        return new Usuario(
                rs.getLong("id"),
                rs.getString("alias"),
                rs.getString("email"),
                rs.getString("password_hash"),
                Rol.valueOf(rs.getString("rol")),
                new Reputacion(rs.getBigDecimal("reputacion")),
                EstadoCuenta.valueOf(rs.getString("estado_cuenta")),
                rs.getString("motivo_suspension"),
                rs.getBoolean("es_simulado"),
                perfil,
                fechaAlta
        );
    }

    private record EntradaReputacion(long id, Reputacion reputacion) {
    }
}
