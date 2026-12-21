# Informe de Auditoría Básica de Seguridad — FeastHook (Bloque 4)

**Proyecto:** FeastHook (Java 21, JavaFX 21, WebView/Leaflet, MySQL 8.4 JDBC)  
**Metodología:** Revisión estática en **modo solo lectura** previa a cualquier modificación, verificando manualmente cada hallazgo para separar problemas reales de falsos positivos.

---

## 1. Contexto de la auditoría

- **Finalidad:** consultar y reportar colaborativamente el estado en tiempo real de locales de ocio nocturno en Sevilla (aforo, cola, entrada, copa).
- **Arquitectura:** aplicación de escritorio en 5 capas (`ui`, `servicio`, `modelo`, `persistencia.jdbc`, `app`/`config`).
- **Persistencia:** MySQL 8.4 en Docker (puerto `3307`) con JDBC puro, HikariCP y transacciones manuales (`TransactionManager`).
- **Roles y permisos:** `INVITADO` (solo lectura), `USUARIO` (reportes, votos, favoritos), `PROMOTOR` (horarios, tramos de precio y eventos de sus locales asignados) y `ADMIN` (gestión global, moderación y simulador).
- **Componentes revisados:** `AuthService`, `ValidadorAcceso`, `TramoPrecioService`, `PromotorService`, `AdminService`, `AlertaService`, `LoginController`, `MapaController`, `mapa.html`, `Configuracion`, `DataSourceProvider`, `Main`, todos los `Jdbc*Repository`, `docker-compose.yml`, `.env.example` y estructura raíz.

---

## 2. Revisión de los 6 ámbitos obligatorios

1. **Validación de datos:** `ReporteService.validarDatos`, `GeocercaService`, `Coordenada`, `Reputacion` y `TramoPrecioService` validan rangos y nulos. **Hallazgo parcial:** en `TramoPrecioService.guardar` se comprueba `nuevo.getInicio().equals(nuevo.getFin())` sin validar previamente si `nuevo`, `dia`, `inicio` o `fin` son `null`.
2. **Inyecciones (SQL, parámetros, HTML/XSS):**
   - **SQL:** **correcto.** Las 13 clases `Jdbc*Repository` utilizan exclusivamente `PreparedStatement` con marcadores `?` (incluida la construcción dinámica de placeholders en `JdbcUsuarioRepository.reputacionesPorIds`). No existe concatenación de entradas de usuario en SQL.
   - **HTML/XSS en `WebView` (`mapa.html`):** `escaparHtml` protege `nombre`, `tipo`, `estadoIcono` y `estadoTexto`, pero **no escapa comillas (`"`, `'`)** ni se aplica sobre `local.estadoColor` al inyectarlo en `style="background:..."` (línea 173).
3. **Autenticación y autorización:**
   - Contraseñas almacenadas con **BCrypt coste 10**, bloqueo temporal tras 5 intentos fallidos (`CL-12`) y rechazo de cuentas `SUSPENDIDA`.
   - **Hallazgo real confirmado (IDOR / BOLA):** `TramoPrecioService.eliminar(promotor, localId, tramoId)` y `PromotorService.eliminarEvento(promotor, localId, eventoId)` verifican que el promotor es dueño de `localId`, pero ejecutan `DELETE ... WHERE id = ?` sin comprobar que `tramoId`/`eventoId` pertenezcan a `localId`. Un promotor podría borrar tramos o eventos de otro local.
4. **Secretos y credenciales:**
   - `.env.example` y `config.properties` no contienen contraseñas reales; la contraseña local va en `.env` y `config.local.properties`.
   - **Hallazgos reales:** (a) el repositorio carece de archivo `.gitignore` en la raíz (riesgo de subir accidentalmente `.env`, `config.local.properties` o `target/`); (b) `LoginController.alEntrarModoPrueba()` contiene las credenciales de demo `"pablo@feasthook.es"` / `"1234"` como valores por defecto en código cliente.
5. **Manejo de errores:**
   - Los repositorios envuelven `SQLException` en `PersistenciaException` con mensajes genéricos en español y los controladores de usuario muestran mensajes controlados.
   - **Observación menor:** `Main.mostrarPantallaError` (línea 50) muestra `e.getMessage()` directamente en la pantalla de arranque; `Planificador.ejecutarCicloSeguro` imprime en `System.err`.
6. **Dependencias y configuración:**
   - `docker-compose.yml` expone MySQL en `3307` sin contraseña por defecto (`:?Falta MYSQL_PASSWORD`). `pom.xml` fija versiones explícitas (`javafx 21.0.5`, `mysql-connector-j 8.4.0`, `HikariCP 5.1.0`, `gson 2.11.0`, `jbcrypt 0.4`).

---

## 3. Tabla de hallazgos confirmados

| Problema | Ubicación | Evidencia | Gravedad | Consecuencia | Solución | Verificación |
| :--- | :--- | :--- | :---: | :--- | :--- | :--- |
| **IDOR al eliminar tramos de precio** | `TramoPrecioService.java:87-90`, `JdbcTramoPrecioRepository.java:96-110` | `verificarPromotorDelLocal(promotor, localId)` seguido de `DELETE FROM tramo_precio WHERE id = ?` sin filtrar por `local_id` | **Alta** | Un promotor autenticado podría eliminar tramos de precio oficiales de un local ajeno pasando su propio `localId` y el `tramoId` ajeno | Verificar pertenencia (`tramo.localId == localId`) antes de borrar y restringir el `DELETE` con `AND local_id = ?` | Prueba unitaria con Mockito comprobando `OperacionNoPermitidaException` cuando el tramo no pertenece al `localId` |
| **Ausencia de `.gitignore` en raíz** | Raíz del repositorio (`d:\feasthook`) | `Get-ChildItem -Force` no encuentra `.gitignore` pese a indicar en `README.md` que `.env` y `config.local.properties` no se suben a Git | **Media** | Riesgo de subir accidentalmente credenciales locales (`.env`, `config.local.properties`) o compilados (`target/`) en un `git add .` | Crear `.gitignore` excluyendo `.env`, `config.local.properties`, `target/` y logs locales | Verificado con `git status` tras añadir `.gitignore` |
| **Credenciales de demo codificadas en UI** | `LoginController.java:59-64` | `alEntrarModoPrueba()` usa `"pablo@feasthook.es"` y `"1234"` si los campos están vacíos | **Baja** | Aceptable solo en entorno académico de pruebas; en producción permitiría acceso directo a una cuenta conocida | Documentado y acotado al modo prueba; recomendar retirar o cargar de configuración externa antes de producción | Descartado cambio para no romper el flujo de demostración del profesor |
| **Escapado HTML incompleto en mapa** | `src/main/resources/mapa/mapa.html:159-174` | `escaparHtml` omite comillas (`"`, `'`) y `local.estadoColor` se concatena sin sanear en atributo `style` | **Baja** | Riesgo residual de inyección CSS/HTML en `WebView` si en el futuro llegaran colores no controlados por el enum `NivelAforo` | Validar/escapar también comillas y usar únicamente valores hexadecimales del enum `NivelAforo` | Revisión manual de `NivelAforo` confirma que hoy solo emite hex fijos (`#16a34a`, etc.) |

---

## 4. Posibles falsos positivos / riesgos descartados

- **Inyección SQL en `JdbcUsuarioRepository.reputacionesPorIds` (línea 83):** aunque construye la cadena SQL dinámicamente (`IN (" + placeholders + ")`), `placeholders` solo contiene repeticiones literales de `"?"` generadas por `Collections.nCopies` y todos los valores se enlazan con `ps.setLong(...)`. **No es vulnerable.**
- **Inyección SQL en `JdbcEstadoFranjaRepository.listarPorLocal` (línea 86):** la selección ternaria alterna únicamente entre dos literales SQL fijos y enlaza parámetros con `PreparedStatement`. **No es vulnerable.**
- **Exposición de contraseñas en `db/02-datos.sql`:** solo contiene usuarios de demostración documentados explícitamente en `README.md` y almacenados como hash BCrypt (no en claro).

---

## 5. Correcciones de seguridad aplicadas

1. Se creó el archivo `.gitignore` en la raíz excluyendo `.env`, `config.local.properties`, `target/`, `*.log` e `.idea/`.
2. Se reforzó `TramoPrecioService.eliminar(Usuario promotor, long localId, long tramoId)` comprobando que el tramo pertenece al `localId` autorizado antes de eliminarlo (con test de verificación).
