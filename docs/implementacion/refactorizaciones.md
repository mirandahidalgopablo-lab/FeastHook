# Refactorizaciones realizadas — FeastHook (Fase 7)

Documento técnico correspondiente a la Fase 7 del proyecto **FeastHook**, con las tres intervenciones de refactorización realizadas sobre la rama `refactor/revision`. Cada intervención detalla la situación inicial, el problema detectado, la propuesta generada por la IA (incluyendo decisiones de diseño adaptadas o descartadas), los cambios aplicados finalmente y la justificación técnica de mejora.

---

## R-01 · Extracción del enum `NivelAforo` para centralizar texto, icono y color accesible

**Archivos afectados:**
- Nuevo: `src/main/java/com/feasthook/modelo/NivelAforo.java`
- Modificados: `src/main/java/com/feasthook/ui/MapaController.java`, `src/main/java/com/feasthook/ui/FichaLocalController.java`

### 1. Fragmento de código inicial (ANTES)

En `MapaController.java` (pintado de marcadores del mapa):

```java
} else {
    int nivel = estado.nivelAforo();
    if (nivel <= 2) {
        texto = nivel + "/5 Tranquilo";
        icono = "●";
        color = "#16a34a";
    } else if (nivel == 3) {
        texto = "3/5 Animado";
        icono = "◐";
        color = "#ca8a04";
    } else if (nivel == 4) {
        texto = "4/5 Lleno";
        icono = "◕";
        color = "#ea580c";
    } else {
        texto = "5/5 A tope";
        icono = "!";
        color = "#dc2626";
    }
}
```

En `FichaLocalController.java` (cabecera textual de la ficha del local):

```java
if (estado.nivelAforo() != null) {
    sb.append("Aforo: ").append(etiquetaAforo(estado.nivelAforo())).append("\n");
}
...
private String etiquetaAforo(int nivel) {
    if (nivel <= 2) {
        return nivel + "/5 · Tranquilo";
    }
    if (nivel == 3) {
        return "3/5 · Animado";
    }
    if (nivel == 4) {
        return "4/5 · Lleno";
    }
    return "5/5 · A tope";
}
```

### 2. Problema identificado

Las etiquetas textuales (`Tranquilo`, `Animado`, `Lleno`, `A tope`), los iconos Unicode (`●`, `◐`, `◕`, `!`) y los colores hexadecimales accesibles (`RNF-09`) del aforo 1–5 estaban duplicados en cascadas `if/else` repartidas entre `MapaController` y `FichaLocalController`. Además, un entero `int` suelto no garantiza rango válido en tiempo de compilación y obliga a repetir literales mágicos en cualquier pantalla nueva (alertas, comparativas o listados).

### 3. Propuesta generada por la IA (y criterio aplicado)

La propuesta inicial evaluada planteaba crear un enum `NivelAforo` dentro del paquete `com.feasthook.modelo` con los atributos `nivel`, `etiqueta`, `icono` y un objeto `javafx.scene.paint.Color`, además de cambiar los campos `Integer` de `Reporte` y `EstadoLocal` directamente al enum.

Se **adaptó** la propuesta descartando esas dos ideas por arquitectura y simplicidad:
1. **No usar `javafx.scene.paint.Color` en `modelo`:** la capa `com.feasthook.modelo` no debe importar clases de JavaFX (regla de separación de capas), y los marcadores del mapa web Leaflet consumen cadenas hexadecimales (`"#16a34a"`). Por tanto, `colorHex` se conserva como `String`.
2. **Mantener `Integer` en `Reporte` / `EstadoLocal`:** se evita romper el esquema de cálculo numérico de consenso (`ConsensoService`) y las firmas ya probadas, realizando la conversión en la frontera de presentación mediante `NivelAforo.desdeNivel(int)`.

### 4. Cambios aplicados finalmente (DESPUÉS)

Nuevo enum `src/main/java/com/feasthook/modelo/NivelAforo.java`:

```java
package com.feasthook.modelo;

public enum NivelAforo {

    MUY_TRANQUILO(1, "Tranquilo", "●", "#16a34a"),
    TRANQUILO(2, "Tranquilo", "●", "#16a34a"),
    ANIMADO(3, "Animado", "◐", "#ca8a04"),
    LLENO(4, "Lleno", "◕", "#ea580c"),
    A_TOPE(5, "A tope", "!", "#dc2626");

    private final int nivel;
    private final String etiqueta;
    private final String icono;
    private final String colorHex;

    // Constructor y getters...

    public static NivelAforo desdeNivel(int nivel) {
        return switch (nivel) {
            case 1 -> MUY_TRANQUILO;
            case 2 -> TRANQUILO;
            case 3 -> ANIMADO;
            case 4 -> LLENO;
            case 5 -> A_TOPE;
            default -> throw new IllegalArgumentException("Nivel de aforo fuera de rango (1-5): " + nivel);
        };
    }

    public String textoMarcador() {
        return nivel + "/5 " + etiqueta;
    }

    public String textoFicha() {
        return nivel + "/5 · " + etiqueta;
    }
}
```

Uso simplificado en `MapaController.java`:

```java
} else {
    NivelAforo nivel = NivelAforo.desdeNivel(estado.nivelAforo());
    texto = nivel.textoMarcador();
    icono = nivel.getIcono();
    color = nivel.getColorHex();
}
```

Uso simplificado en `FichaLocalController.java` (se elimina por completo el método privado `etiquetaAforo`):

```java
if (estado.nivelAforo() != null) {
    sb.append("Aforo: ").append(NivelAforo.desdeNivel(estado.nivelAforo()).textoFicha()).append("\n");
}
```

### 5. Justificación de mejora

- **Única fuente de verdad (`RNF-09`):** cualquier ajuste en colores o símbolos accesibles se realiza en un solo archivo y se refleja automáticamente en mapa y ficha.
- **Legibilidad y eliminación de complejidad ciclomática:** se reemplazan dos cadenas `if/else` de 28 líneas en total por un `switch` declarativo y 4 líneas limpias en los controladores.
- **Seguridad frente a valores fuera de rango:** `desdeNivel(int)` falla rápido con `IllegalArgumentException` ante valores distintos de `1..5`.

---

## R-02 · Unificación de la validación de sesión, cuenta y rol en `ValidadorAcceso`

**Archivos afectados:**
- Nuevo: `src/main/java/com/feasthook/servicio/ValidadorAcceso.java`
- Modificados: `src/main/java/com/feasthook/servicio/ReporteService.java`, `src/main/java/com/feasthook/servicio/VotoService.java`

### 1. Fragmento de código inicial (ANTES)

En `ReporteService.java`:

```java
private void validarUsuarioPuedeReportar(Usuario usuario) {
    if (usuario == null) {
        throw new OperacionNoPermitidaException("Debes iniciar sesión para emitir un reporte");
    }
    if (usuario.getEstado() == EstadoCuenta.SUSPENDIDA) {
        throw new CuentaSuspendidaException(usuario.getMotivoSuspension());
    }
    if (usuario.getRol() == Rol.PROMOTOR || !usuario.puedeReportar()) {
        throw new OperacionNoPermitidaException("Tu cuenta no tiene permiso para emitir reportes");
    }
}
```

En `VotoService.java`:

```java
private void validarUsuarioPuedeVotar(Usuario usuario) {
    if (usuario == null) {
        throw new OperacionNoPermitidaException("Debes iniciar sesión para votar reportes");
    }
    if (usuario.getEstado() == EstadoCuenta.SUSPENDIDA) {
        throw new CuentaSuspendidaException(usuario.getMotivoSuspension());
    }
    if (usuario.getRol() == Rol.PROMOTOR || !usuario.puedeReportar()) {
        throw new OperacionNoPermitidaException("Tu cuenta no tiene permiso para votar reportes");
    }
}
```

### 2. Problema identificado

Las reglas de acceso `RN-01.6` (emitir reportes) y `RN-04.3` (votar reportes) comprobaban exactamente la misma lógica en dos servicios distintos: existencia de sesión (`usuario == null`), estado suspendido (`CuentaSuspendidaException`) y restricción para el rol `PROMOTOR` (`OperacionNoPermitidaException`). Si mañana cambia la regla de permisos (por ejemplo, requerir verificación adicional o modificar roles permitidos), habría que recordar actualizar ambos métodos por separado, con riesgo de inconsistencias de seguridad.

### 3. Propuesta generada por la IA (y criterio aplicado)

La IA sugirió inicialmente dos alternativas:
1. Mover la comprobación dentro de `GeocercaService` (descartada: `GeocercaService` solo debe encargarse de distancias Haversine y desplazamientos imposibles, no de reglas de rol o suspensión de cuenta).
2. Crear un servicio inyectable más en `AppContext` (`AutorizacionService`) o añadir la excepción directamente en la entidad `Usuario` (descartado porque las entidades del paquete `modelo` no deberían lanzar excepciones de flujo de negocio que mezclan mensajes orientados a cada caso de uso).

Se optó por una clase utilitaria de paquete/servicio sencilla (`ValidadorAcceso`) con un método estático parametrizado con la acción (`"emitir reportes"` / `"votar reportes"`), evitando añadir nuevas dependencias a los constructores ya existentes en `AppContext` y `SimuladorNoche`.

### 4. Cambios aplicados finalmente (DESPUÉS)

Nueva clase `src/main/java/com/feasthook/servicio/ValidadorAcceso.java`:

```java
package com.feasthook.servicio;

import com.feasthook.excepcion.CuentaSuspendidaException;
import com.feasthook.excepcion.OperacionNoPermitidaException;
import com.feasthook.modelo.EstadoCuenta;
import com.feasthook.modelo.Rol;
import com.feasthook.modelo.Usuario;

public final class ValidadorAcceso {

    private ValidadorAcceso() {
    }

    public static void verificarPermisoParticipacion(Usuario usuario, String accion) {
        if (usuario == null) {
            throw new OperacionNoPermitidaException("Debes iniciar sesión para " + accion);
        }
        if (usuario.getEstado() == EstadoCuenta.SUSPENDIDA) {
            throw new CuentaSuspendidaException(usuario.getMotivoSuspension());
        }
        if (usuario.getRol() == Rol.PROMOTOR || !usuario.puedeReportar()) {
            throw new OperacionNoPermitidaException("Tu cuenta no tiene permiso para " + accion);
        }
    }
}
```

Llamadas en `ReporteService.java` y `VotoService.java`:

```java
// ReporteService.emitir(...)
ValidadorAcceso.verificarPermisoParticipacion(usuario, "emitir reportes");

// VotoService.votar(...)
ValidadorAcceso.verificarPermisoParticipacion(votante, "votar reportes");
```

### 5. Justificación de mejora

- **Principio DRY aplicado a seguridad (`RN-01.6`, `RN-04.3`):** la política de cuenta suspendida y prohibición a promotores vive en un único método verificado.
- **Sin impacto en firmas ni tests:** al ser un utilitario estático en `com.feasthook.servicio`, no altera las inyecciones de `AppContext` ni el arranque del simulador.
- **Limpieza de imports:** se eliminan imports innecesarios (`EstadoCuenta`, `Rol`, `CuentaSuspendidaException`) tanto en `ReporteService` como en `VotoService`.

---

## R-03 · Extracción de `JdbcSupport` para eliminar código JDBC repetitivo

**Archivos afectados:**
- Nuevo: `src/main/java/com/feasthook/persistencia/jdbc/JdbcSupport.java`
- Modificados: `JdbcReporteRepository.java`, `JdbcLocalRepository.java`, `JdbcUsuarioRepository.java`, `JdbcTramoPrecioRepository.java`, `JdbcEventoRepository.java`

### 1. Fragmento de código inicial (ANTES)

Cinco repositorios JDBC repetían de forma casi idéntica la apertura de conexión desde `TransactionManager`, el `PreparedStatement`, el bucle `while (rs.next())`, la captura de `SQLException` envuelta en `PersistenciaException`, el bloque `finally { tm.liberarConexion(con); }` y su propia interfaz funcional `@FunctionalInterface private interface ParametrosSetter`. Además, la conversión UTC `Timestamp <-> Instant` se repetía en `JdbcReporteRepository` y `JdbcUsuarioRepository`.

Ejemplo representativo en `JdbcReporteRepository.java` (repetido en otros 4 repositorios):

```java
private List<Reporte> consultar(String sql, ParametrosSetter setter) {
    List<Reporte> resultado = new ArrayList<>();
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
        throw new PersistenciaException("Error al consultar reportes", e);
    } finally {
        tm.liberarConexion(con);
    }
}

private static Timestamp aUtc(Instant instante) {
    return Timestamp.valueOf(LocalDateTime.ofInstant(instante, ZoneOffset.UTC));
}

private static Instant desdeUtc(Timestamp ts) {
    return ts.toLocalDateTime().toInstant(ZoneOffset.UTC);
}

@FunctionalInterface
private interface ParametrosSetter {
    void aplicar(PreparedStatement ps) throws SQLException;
}
```

### 2. Problema identificado

Más de 120 líneas idénticas de fontanería JDBC (`try-catch-finally`, manejo de conexiones y cinco interfaces privadas `ParametrosSetter` duplicadas) dificultaban el mantenimiento de la capa de persistencia: cualquier ajuste en el manejo de recursos o conversión horaria UTC requería editar cinco clases independientes.

### 3. Propuesta generada por la IA (y criterio aplicado)

La propuesta inicial contemplaba crear una superclase abstracta genérica `BaseJdbcRepository<T, ID>` con métodos plantilla abstractos `mapear(ResultSet)` y operaciones CRUD genéricas.

Se **descartó** la herencia genérica por **composición explícita** (`JdbcSupport`) por dos razones:
1. Cada repositorio tiene consultas específicas distintas (bloqueos `FOR UPDATE`, claves primarias compuestas o métodos parciales como `actualizarEstado` y `actualizarReputacion`) que no encajan de forma natural en una única interfaz padre genérica.
2. La composición con `JdbcSupport` mantiene el código muy directo y legible sin jerarquías de genéricos complejas, conservando además exactamente el texto descriptivo de cada `PersistenciaException`.

### 4. Cambios aplicados finalmente (DESPUÉS)

Nueva clase `src/main/java/com/feasthook/persistencia/jdbc/JdbcSupport.java`:

```java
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
```

Delegación limpia en los repositorios (ejemplo en `JdbcUsuarioRepository.java` y `JdbcEventoRepository.java`):

```java
private Optional<Usuario> buscarUno(String sql, JdbcSupport.ParametrosSetter setter) {
    return jdbcSupport.buscarUno(sql, setter, this::mapear, "Error al consultar usuarios");
}

private List<Usuario> listarVarios(String sql, JdbcSupport.ParametrosSetter setter) {
    return jdbcSupport.consultarLista(sql, setter, this::mapear, "Error al consultar usuarios");
}
```

### 5. Justificación de mejora

- **Reducción de duplicación:** se eliminan ~100 líneas repetidas entre 5 repositorios y 5 interfaces privadas `ParametrosSetter` duplicadas.
- **Seguridad de conexiones y conversión UTC centralizada:** la apertura/cierre mediante `TransactionManager` y la conversión a `ZoneOffset.UTC` quedan garantizadas desde un único punto.
- **Composición frente a herencia:** los repositorios siguen implementando directamente sus interfaces del dominio (`ReporteRepository`, `LocalRepository`, etc.) manteniendo una lectura lineal y clara.

---

## Verificación tras las refactorizaciones

Tras la aplicación de `R-01`, `R-02` y `R-03`, se compiló el proyecto completo (115 archivos Java) y se ejecutó la batería de pruebas:

```text
mvn test -> Tests run: 5, Failures: 0, Errors: 0, Skipped: 0 (BUILD SUCCESS)
```
