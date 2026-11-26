package com.feasthook.persistencia.jdbc;

import com.feasthook.config.Configuracion;
import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;

import javax.sql.DataSource;

/**
 * Configura y mantiene el pool de conexiones HikariCP con los datos de Configuracion.
 */
public class DataSourceProvider {

    private final HikariDataSource dataSource;

    public DataSourceProvider(Configuracion config) {
        HikariConfig hc = new HikariConfig();
        hc.setJdbcUrl(config.texto("db.url"));
        hc.setUsername(config.texto("db.usuario"));
        hc.setPassword(config.texto("db.password"));
        hc.setPoolName("FeastHookPool");
        hc.setMaximumPoolSize(10);
        hc.setMinimumIdle(2);
        hc.setConnectionTimeout(5000);
        this.dataSource = new HikariDataSource(hc);
    }

    public DataSource getDataSource() {
        return dataSource;
    }

    public void cerrar() {
        if (!dataSource.isClosed()) {
            dataSource.close();
        }
    }
}
