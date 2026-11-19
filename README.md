# FeastHook

Aplicación de escritorio para universitarios de Sevilla que muestra en un mapa cómo están esta noche los locales de ocio: aforo, cola, precio de la entrada y de la copa. Los datos salen de los reportes que mandan los propios usuarios desde el local, y un motor de consenso los combina dando más peso a los reportes recientes y a los usuarios con mejor reputación.

Es el Proyecto Integral II (implementación). El análisis y diseño está en `FeastHook - Documento de Analisis y Diseno.pdf`.

## Tecnologías

| Parte | Tecnología |
|---|---|
| Lenguaje | Java 21 |
| Construcción | Maven |
| Interfaz | JavaFX 21 (FXML + CSS) |
| Mapa | Leaflet dentro de un `WebView` |
| Base de datos | MySQL 8 en Docker |
| Acceso a datos | JDBC + HikariCP |
| Contraseñas | jBCrypt |
| JSON para el mapa | Gson |
| Pruebas | JUnit 5 |

No uso Spring ni JPA. Las dependencias entre clases se montan a mano en una clase `AppContext`.

## Requisitos

- JDK 21. Con JDK 24 o posterior `mvn javafx:run` falla con `Module jdk.jsobject not found`, porque JavaFX 21 necesita ese módulo y esos JDK ya no lo traen.
- Maven 3.9 o superior.
- Docker Desktop.

## Cómo ejecutarlo

```
cp .env.example .env        # y poner contraseñas
docker compose up -d
mvn javafx:run
```

El primer `docker compose up -d` crea la base de datos `feasthook` y ejecuta los scripts de la carpeta `db/`. MySQL queda escuchando en el puerto 3307 para no chocar con un MySQL instalado en el equipo.

La aplicación lee la configuración de `src/main/resources/config.properties`, que no lleva la contraseña real. Para ponerla, crea en la carpeta del proyecto un fichero `config.local.properties` (no se sube a Git) con la misma contraseña que `MYSQL_PASSWORD` en el `.env`:

```
db.password=tu_contraseña
```

Cualquier otra clave de `config.properties` también se puede cambiar en ese fichero.
