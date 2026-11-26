package com.feasthook.persistencia.jdbc;

import com.feasthook.excepcion.PersistenciaException;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.function.Supplier;

/**
 * Gestor de transacciones JDBC basado en ThreadLocal.
 * Permite que varios repositorios compartan la misma conexión dentro de enTransaccion(...)
 * para asegurar la atomicidad exigida por RNF-07.
 */
public class TransactionManager {

    private final DataSource dataSource;
    private final ThreadLocal<Connection> conexionActual = new ThreadLocal<>();

    public TransactionManager(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    public <T> T enTransaccion(Supplier<T> trabajo) {
        // Si ya estamos dentro de una transacción en este hilo, reutilizamos la misma conexión
        if (conexionActual.get() != null) {
            return trabajo.get();
        }

        Connection con = null;
        boolean autoCommitAnterior = true;
        try {
            con = dataSource.getConnection();
            autoCommitAnterior = con.getAutoCommit();
            con.setAutoCommit(false);
            conexionActual.set(con);

            T resultado = trabajo.get();
            con.commit();
            return resultado;
        } catch (RuntimeException e) {
            hacerRollback(con);
            throw e;
        } catch (SQLException e) {
            hacerRollback(con);
            throw new PersistenciaException("Error al iniciar o confirmar la transacción", e);
        } finally {
            conexionActual.remove();
            if (con != null) {
                try {
                    con.setAutoCommit(autoCommitAnterior);
                } catch (SQLException ignored) {
                }
                try {
                    con.close();
                } catch (SQLException ignored) {
                }
            }
        }
    }

    public void enTransaccion(Runnable trabajo) {
        enTransaccion(() -> {
            trabajo.run();
            return null;
        });
    }

    public Connection conexionActual() throws SQLException {
        Connection con = conexionActual.get();
        if (con != null) {
            return con;
        }
        return dataSource.getConnection();
    }

    /**
     * Cierra la conexión solo si no pertenece a una transacción activa en el hilo actual.
     */
    public void liberarConexion(Connection con) {
        if (con != null && con != conexionActual.get()) {
            try {
                con.close();
            } catch (SQLException ignored) {
            }
        }
    }

    private void hacerRollback(Connection con) {
        if (con != null) {
            try {
                con.rollback();
            } catch (SQLException ignored) {
            }
        }
    }
}
