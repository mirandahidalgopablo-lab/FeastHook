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
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class JdbcUsuarioRepository implements UsuarioRepository {

    private static final String COLUMNAS =
            "id, alias, email, password_hash, rol, reputacion, estado_cuenta, "
                    + "motivo_suspension, es_simulado, perfil_simulado, fecha_alta";

    private final TransactionManager tm;

    public JdbcUsuarioRepository(TransactionManager tm) {
        this.tm = tm;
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
                ps.setTimestamp(10, Timestamp.valueOf(LocalDateTime.ofInstant(fecha, ZoneOffset.UTC)));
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

    private Optional<Usuario> buscarUno(String sql, ParametrosSetter setter) {
        List<Usuario> lista = listarVarios(sql, setter);
        return lista.isEmpty() ? Optional.empty() : Optional.of(lista.get(0));
    }

    private List<Usuario> listarVarios(String sql, ParametrosSetter setter) {
        List<Usuario> resultado = new ArrayList<>();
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
            throw new PersistenciaException("Error al consultar usuarios", e);
        } finally {
            tm.liberarConexion(con);
        }
    }

    private Usuario mapear(ResultSet rs) throws SQLException {
        String perfilStr = rs.getString("perfil_simulado");
        PerfilSimulado perfil = perfilStr != null ? PerfilSimulado.valueOf(perfilStr) : null;
        Timestamp fechaTs = rs.getTimestamp("fecha_alta");
        Instant fechaAlta = fechaTs != null ? fechaTs.toLocalDateTime().toInstant(ZoneOffset.UTC) : null;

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

    @FunctionalInterface
    private interface ParametrosSetter {
        void aplicar(PreparedStatement ps) throws SQLException;
    }
}
