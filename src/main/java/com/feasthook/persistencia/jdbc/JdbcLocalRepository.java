package com.feasthook.persistencia.jdbc;

import com.feasthook.excepcion.PersistenciaException;
import com.feasthook.modelo.Coordenada;
import com.feasthook.modelo.Local;
import com.feasthook.modelo.TipoLocal;
import com.feasthook.persistencia.LocalRepository;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class JdbcLocalRepository implements LocalRepository {

    private static final String COLUMNAS =
            "id, nombre, tipo, latitud, longitud, direccion, aforo_legal, activo, promotor_id";

    private final TransactionManager tm;

    public JdbcLocalRepository(TransactionManager tm) {
        this.tm = tm;
    }

    @Override
    public Optional<Local> buscarPorId(Long id) {
        String sql = "SELECT " + COLUMNAS + " FROM local WHERE id = ?";
        List<Local> lista = consultar(sql, ps -> ps.setLong(1, id));
        return lista.isEmpty() ? Optional.empty() : Optional.of(lista.get(0));
    }

    @Override
    public Optional<Local> bloquearPorId(long localId) {
        String sql = "SELECT " + COLUMNAS + " FROM local WHERE id = ? FOR UPDATE";
        List<Local> lista = consultar(sql, ps -> ps.setLong(1, localId));
        return lista.isEmpty() ? Optional.empty() : Optional.of(lista.get(0));
    }

    @Override
    public List<Local> listarActivos() {
        String sql = "SELECT " + COLUMNAS + " FROM local WHERE activo = TRUE ORDER BY nombre";
        return consultar(sql, ps -> {});
    }

    @Override
    public List<Local> listarTodos() {
        String sql = "SELECT " + COLUMNAS + " FROM local ORDER BY nombre";
        return consultar(sql, ps -> {});
    }

    @Override
    public List<Local> listarPorPromotor(long promotorId) {
        String sql = "SELECT " + COLUMNAS + " FROM local WHERE promotor_id = ? ORDER BY nombre";
        return consultar(sql, ps -> ps.setLong(1, promotorId));
    }

    @Override
    public Local guardar(Local local) {
        if (local.getId() == null) {
            return insertar(local);
        }
        return actualizar(local);
    }

    private Local insertar(Local l) {
        String sql = "INSERT INTO local (nombre, tipo, latitud, longitud, direccion, aforo_legal, activo, promotor_id) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, ?)";
        Connection con = null;
        try {
            con = tm.conexionActual();
            try (PreparedStatement ps = con.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
                establecerParametros(ps, l);
                ps.executeUpdate();
                try (ResultSet claves = ps.getGeneratedKeys()) {
                    if (claves.next()) {
                        l.setId(claves.getLong(1));
                    }
                }
                return l;
            }
        } catch (SQLException e) {
            throw new PersistenciaException("Error al guardar el local " + l.getNombre(), e);
        } finally {
            tm.liberarConexion(con);
        }
    }

    private Local actualizar(Local l) {
        String sql = "UPDATE local SET nombre = ?, tipo = ?, latitud = ?, longitud = ?, "
                + "direccion = ?, aforo_legal = ?, activo = ?, promotor_id = ? WHERE id = ?";
        Connection con = null;
        try {
            con = tm.conexionActual();
            try (PreparedStatement ps = con.prepareStatement(sql)) {
                establecerParametros(ps, l);
                ps.setLong(9, l.getId());
                ps.executeUpdate();
                return l;
            }
        } catch (SQLException e) {
            throw new PersistenciaException("Error al actualizar el local " + l.getId(), e);
        } finally {
            tm.liberarConexion(con);
        }
    }

    private void establecerParametros(PreparedStatement ps, Local l) throws SQLException {
        ps.setString(1, l.getNombre());
        ps.setString(2, l.getTipo().name());
        ps.setDouble(3, l.getUbicacion().latitud());
        ps.setDouble(4, l.getUbicacion().longitud());
        ps.setString(5, l.getDireccion());
        ps.setInt(6, l.getAforoLegal());
        ps.setBoolean(7, l.isActivo());
        if (l.getPromotorId() == null) {
            ps.setNull(8, Types.BIGINT);
        } else {
            ps.setLong(8, l.getPromotorId());
        }
    }

    private List<Local> consultar(String sql, ParametrosSetter setter) {
        List<Local> resultado = new ArrayList<>();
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
            throw new PersistenciaException("Error al consultar locales", e);
        } finally {
            tm.liberarConexion(con);
        }
    }

    private Local mapear(ResultSet rs) throws SQLException {
        long promId = rs.getLong("promotor_id");
        Long promotorId = rs.wasNull() ? null : promId;
        Coordenada coord = new Coordenada(rs.getDouble("latitud"), rs.getDouble("longitud"));
        return new Local(
                rs.getLong("id"),
                rs.getString("nombre"),
                TipoLocal.valueOf(rs.getString("tipo")),
                coord,
                rs.getString("direccion"),
                rs.getInt("aforo_legal"),
                rs.getBoolean("activo"),
                promotorId
        );
    }

    @FunctionalInterface
    private interface ParametrosSetter {
        void aplicar(PreparedStatement ps) throws SQLException;
    }
}
