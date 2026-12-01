# FeastHook — Documento de Análisis y Diseño (v2.0)

**Versión:** 2.0 (actualizada tras la implementación, refactorización y optimización en Java 21 + JavaFX 21 + MySQL 8)  
**Referencia previa:** `FeastHook - Documento de Analisis y Diseno.pdf` (v1.0)

---

## 1. Cambios respecto a la versión 1.0

Durante la implementación de la aplicación se mantuvieron íntegramente el modelo de dominio, los requisitos funcionales principales y las reglas de negocio `RN-01` a `RN-05`, introduciendo los siguientes ajustes técnicos documentados respecto al documento v1.0:

| Qué cambió | Apartado afectado | Motivo |
| :--- | :--- | :--- |
| **MySQL 8.4 ejecutado en Docker** (`docker-compose.yml` en puerto `3307`) y credenciales aisladas en `.env` + `config.local.properties` | Entorno y despliegue (`RNF-05`, `6.11`) | Garantiza un entorno reproducible idéntico con carga automática de `db/01-schema.sql` y `db/02-datos.sql`, evitando colisiones con instalaciones locales en `3306` y filtraciones de contraseñas en Git. |
| **Columna generada `simulacion_clave`** (`GENERATED ALWAYS AS (IFNULL(simulacion_id, 0)) STORED`) y `CONSTRAINT uq_estado_franja` | Modelo de datos SQL (`6.10.6`, tabla `estado_franja`) | En MySQL un índice `UNIQUE` permite múltiples filas con `simulacion_id IS NULL` como si fueran distintas. La columna calculada asegura unicidad también en datos reales (`simulacion_id = NULL -> 0`) para que `ON DUPLICATE KEY UPDATE` funcione correctamente. |
| **Leaflet 1.9.4 en local y teselas OpenStreetMap con filtro oscuro** (`src/main/resources/mapa/leaflet/`) y lista offline (`CL-31`) | Mapa web e infraestructura (`6.14`, `RNF-09`) | Cargar Leaflet localmente elimina la dependencia de CDN y evita errores `API KEY REQUIRED` devueltos por CARTO en `WebView`; el modo lista lateral mantiene operativa la aplicación sin conexión. |
| **Incorporación de Gson 2.11.0** (`pom.xml`) | Dependencias (`6.14`) | Necesario para serializar los marcadores del mapa hacia JavaScript (`pintarLocales`) y guardar/leer los parámetros de simulación en la columna JSON de `simulacion`. |
| **Clases nuevas creadas en implementación, refactorización y optimización** | Diseño de clases (`6.12`) | Se añadieron `AppContext` (inyección manual), `SesionActual`, `Navegador`, `RelojAplicacion` (Modo Prueba), `RelojSimulado`, `ParametrosConsenso`, `NivelAforo` (`R-01`), `ValidadorAcceso` (`R-02`), `JdbcSupport` (`R-03`) y caché de horarios con invalidación en `LocalService`/`PromotorService` (`O-02`) + carga en lote `reputacionesPorIds` (`O-01`). |
| **Funcionalidades diferidas respecto al alcance v1** | Alcance / futuras entregas | Quedan fuera de esta primera versión ejecutable la exportación a CSV de informes del simulador, las gráficas visuales de curva real vs. estimada, el panel específico de revisión de apelaciones de cuentas suspendidas y el informe de cobertura JaCoCo. |

---

## 2. Arquitectura en capas implementada

El sistema sigue estrictamente una arquitectura en **5 capas** desacopladas mediante inyección manual en `com.feasthook.app.AppContext` (sin Spring, JPA ni Lombok):

```mermaid
flowchart TD
    UI["Presentación: JavaFX 21 (FXML + CSS oscuro) + WebView Leaflet"] --> CTRL["Controladores: com.feasthook.ui.*"]
    CTRL --> SRV["Lógica de Negocio: com.feasthook.servicio.*"]
    SRV --> MOD["Dominio: com.feasthook.modelo.* y com.feasthook.excepcion.*"]
    SRV --> PERS["Persistencia: Interfaces Repository + com.feasthook.persistencia.jdbc.*"]
    PERS --> DB[("MySQL 8.4 en Docker (13 tablas, puerto 3307)")]
    UTIL["Utilidades transversales: EventBus, Configuracion, RelojSimulado"] -.-> CTRL
    UTIL -.-> SRV
```

- **Presentación y controladores (`src/main/resources/fxml/`, `com.feasthook.ui.*`):** `LoginController`, `MapaController` (con clase puente `PuenteJs`), `FichaLocalController`, `ReporteController`, `ReportesRecientesController`, `MiActividadController`, `AlertasController`, `PromotorController`, `AdminController`, `SimuladorController` y `Navegador`.
- **Servicios (`com.feasthook.servicio.*`):** `AuthService` (BCrypt), `HorarioService`, `LocalService` (con caché de horarios invalidable), `GeocercaService` (Haversine y desplazamiento), `ConsensoService` (decaimiento temporal, fiabilidad, mediana ponderada optimizada y MAD), `ValidadorAcceso`, `ReporteService`, `ReputacionService`, `VotoService`, `Planificador`, `TramoPrecioService`, `PromotorService`, `FavoritoService`, `AlertaService`, `AdminService` y `SimuladorNoche`.
- **Persistencia JDBC (`com.feasthook.persistencia.*`):** `DataSourceProvider` (HikariCP), `TransactionManager` (`ThreadLocal<Connection>` con `rollback` automático y bloqueo pesimista `SELECT ... FOR UPDATE`), `JdbcSupport` y los 13 repositorios `Jdbc*`.

---

## 3. Diagrama de clases principales (dominio y núcleo de negocio)

```mermaid
classDiagram
    class Usuario {
        -Long id
        -String alias
        -Rol rol
        -Reputacion reputacion
        -EstadoCuenta estado
        +puedeReportar() boolean
    }
    class Local {
        -Long id
        -String nombre
        -TipoLocal tipo
        -Coordenada ubicacion
        -boolean activo
    }
    class Reporte {
        -Long id
        -Instant instante
        -LocalDate nocheOperativa
        -Integer nivelAforo
        -Integer colaMin
        -BigDecimal precioEntrada
        -BigDecimal precioCopa
        -double distanciaM
        -EstadoReporte estado
    }
    class NivelAforo {
        <<enumeration>>
        MUY_TRANQUILO
        TRANQUILO
        ANIMADO
        LLENO
        A_TOPE
        +desdeNivel(int) NivelAforo
        +textoMarcador() String
        +textoFicha() String
    }
    class ConsensoService {
        +peso(double edadMin) double
        +fiabilidad(double S) double
        +calcular(List~Reporte~, Map, Instant) EstadoLocal
        +esAnomalo(Reporte, List, Map, Reputacion, Instant) boolean
    }
    class ReporteService {
        +emitir(...) Reporte
        +calcularEstadoActual(long localId) EstadoLocal
        +recalcularYEvaluarAlertas(long localId) EstadoLocal
    }
    class VotoService {
        +votar(...) Voto
    }
    class ValidadorAcceso {
        +verificarPermisoParticipacion(Usuario, String)$
    }
    class JdbcSupport {
        +consultarLista(...) List
        +buscarUno(...) Optional
    }

    Usuario "1" --> "*" Reporte : emite
    Local "1" --> "*" Reporte : recibe
    ReporteService --> ConsensoService : calcula estado
    ReporteService --> ValidadorAcceso : valida acceso
    VotoService --> ValidadorAcceso : valida acceso
    MapaController --> NivelAforo : representa aforo
```

---

## 4. Modelo de datos MySQL (13 tablas)

Definido íntegramente en `db/01-schema.sql` con restricciones `PRIMARY KEY`, `FOREIGN KEY`, `UNIQUE`, `CHECK` e índices de consulta temporal:

1. `usuario` (roles `USUARIO`, `PROMOTOR`, `ADMIN`, reputación `[0.10, 2.00]`, contraseña BCrypt).
2. `local` (coordenadas, tipo, aforo legal y promotor asignado).
3. `horario` (`UNIQUE(local_id, dia_semana)`).
4. `tramo_precio` (tramos de precio por día de la semana sin solapes `RN-05.2`).
5. `evento_noche` (eventos programados por local y `noche_operativa`).
6. `simulacion` (semilla, JSON de parámetros y resumen de evaluación).
7. `reporte` (datos parciales/completos, `distancia_m` sin almacenar coordenadas de usuario `RNF-02`, índice `(local_id, instante)` y `(usuario_id, local_id, instante)`).
8. `voto` (`UNIQUE(reporte_id, usuario_id)`).
9. `cambio_reputacion` (trazabilidad de `+0,05` y `-0,15` por resolución).
10. `estado_franja` (histórico cada 15 minutos con columna generada `simulacion_clave`).
11. `favorito` (`PK(usuario_id, local_id)`).
12. `alerta` (`DISCREPANCIA_PRECIO` y `LOCAL_VACIO`).
13. `notificacion` (buzón de campana para usuarios con locales favoritos).

---

## 5. Reglas de negocio y calidad verificadas

- **RN-01 (Emisión y anti-abuso):** geocerca `150 m`, precisión máxima `50 m`, intervalo mínimo `15 min`, desplazamiento imposible (`30 km/h`), horario de local abierto y rol válido (`ValidadorAcceso`).
- **RN-02 y RN-03 (Consenso y anomalías):** decaimiento exponencial `T½ = 20 min`, caducidad `t_max = 90 min`, mínimo `S_min = 1,5`, mediana ponderada sin boxing ni ordenación innecesaria (`O-03`), filtro MAD con tolerancia mínima `δ` y corroboración en `20 min` por `2` usuarios. Verificado `< 200 ms` con `500` reportes (`RNF-04`).
- **RN-04 (Reputación y votos):** voto único dentro de geocerca, saldo de descarte `<= -2,0`, límite `20 votos/noche`, bloqueo transaccional `SELECT ... FOR UPDATE` (`CL-11`) y recompensa asimétrica (`+0,05 / -0,15`).
- **RN-05 (Operación nocturna y alertas):** noche operativa `18:00–07:59`, tramos sin solapes ni huecos y detección atómica de alertas `DISCREPANCIA_PRECIO` y `LOCAL_VACIO`.

---

## 6. Documentación complementaria de implementación

- Refactorizaciones (Fase 7): [`docs/implementacion/refactorizaciones.md`](implementacion/refactorizaciones.md)
- Optimizaciones y mediciones (Fase 8): [`docs/implementacion/optimizaciones.md`](implementacion/optimizaciones.md)
- Registro de uso de IA: [`docs/ia/registro-ia-implementacion.md`](ia/registro-ia-implementacion.md)
