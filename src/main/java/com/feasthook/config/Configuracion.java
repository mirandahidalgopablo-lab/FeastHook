package com.feasthook.config;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/**
 * Parámetros de la aplicación. Carga config.properties del classpath y,
 * si existe, config.local.properties del directorio de trabajo, cuyas claves
 * sustituyen a las del primero (ahí va la contraseña real de la base de datos).
 */
public class Configuracion {

    private static final String FICHERO_BASE = "/config.properties";
    private static final Path FICHERO_LOCAL = Path.of("config.local.properties");

    private final Properties propiedades = new Properties();

    public Configuracion() {
        cargarBase();
        cargarLocal();
    }

    private void cargarBase() {
        try (InputStream entrada = Configuracion.class.getResourceAsStream(FICHERO_BASE)) {
            if (entrada == null) {
                throw new IllegalStateException("No se encuentra " + FICHERO_BASE + " en el classpath");
            }
            // Se lee como UTF-8 para que no se rompan las tildes
            propiedades.load(new InputStreamReader(entrada, StandardCharsets.UTF_8));
        } catch (IOException e) {
            throw new IllegalStateException("No se ha podido leer " + FICHERO_BASE, e);
        }
    }

    private void cargarLocal() {
        if (!Files.exists(FICHERO_LOCAL)) {
            return;
        }
        try (Reader lector = Files.newBufferedReader(FICHERO_LOCAL, StandardCharsets.UTF_8)) {
            propiedades.load(lector);
        } catch (IOException e) {
            throw new IllegalStateException("No se ha podido leer " + FICHERO_LOCAL, e);
        }
    }

    public String texto(String clave) {
        String valor = propiedades.getProperty(clave);
        if (valor == null) {
            throw new IllegalStateException("Falta el parámetro '" + clave + "' en config.properties");
        }
        return valor.trim();
    }

    public int entero(String clave) {
        String valor = texto(clave);
        try {
            return Integer.parseInt(valor);
        } catch (NumberFormatException e) {
            throw new IllegalStateException("El parámetro '" + clave + "' tiene que ser un número entero y vale '" + valor + "'");
        }
    }

    public double decimal(String clave) {
        String valor = texto(clave);
        try {
            return Double.parseDouble(valor);
        } catch (NumberFormatException e) {
            throw new IllegalStateException("El parámetro '" + clave + "' tiene que ser un número decimal y vale '" + valor + "'");
        }
    }
}
