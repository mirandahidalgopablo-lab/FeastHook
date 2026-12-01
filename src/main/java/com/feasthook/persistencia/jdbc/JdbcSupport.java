package com.feasthook.persistencia.jdbc;

import com.feasthook.excepcion.PersistenciaException;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Utilidad compartida para evitar código JDBC repetido en los repositorios:
 * apertura y liberación de conexiones, consultas de lista o elemento único
 * y conversión de instantes UTC.
 */
public class JdbcSupport {

    private final TransactionManager tm;

    public JdbcSupport(TransactionManager tm) {
        this.tm = tm;
    }

    @FunctionalInterface
    public interface ParametrosSetter {
        void aplicar(PreparedStatement ps) throws SQLException;
    }

    @FunctionalInterface
    public interface MapeadorFila<T> {
        T mapear(ResultSet rs) throws SQLException;
    }

    public <T> List<T> consultarLista(String sql,
                                      ParametrosSetter setter,
                                      MapeadorFila<T> mapeador,
                                      String mensajeError) {
        List<T> resultado = new ArrayList<>();
        Connection con = null;
        try {
            con = tm.conexionActual();
            try (PreparedStatement ps = con.prepareStatement(sql)) {
                setter.aplicar(ps);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        resultado.add(mapeador.mapear(rs));
                    }
                }
            }
            return resultado;
        } catch (SQLException e) {
            throw new PersistenciaException(mensajeError, e);
        } finally {
            tm.liberarConexion(con);
        }
    }

    public <T> Optional<T> buscarUno(String sql,
                                     ParametrosSetter setter,
                                     MapeadorFila<T> mapeador,
                                     String mensajeError) {
        List<T> lista = consultarLista(sql, setter, mapeador, mensajeError);
        return lista.isEmpty() ? Optional.empty() : Optional.of(lista.get(0));
    }

    public static Timestamp aUtc(Instant instante) {
        return Timestamp.valueOf(LocalDateTime.ofInstant(instante, ZoneOffset.UTC));
    }

    public static Instant desdeUtc(Timestamp ts) {
        return ts.toLocalDateTime().toInstant(ZoneOffset.UTC);
    }
}
