# FeastHook

Aplicación de escritorio en **Java 21 y JavaFX 21** para consultar en tiempo real el estado de los locales de ocio nocturno de Sevilla (aforo, tiempo de cola, precio de entrada y precio de copa) a partir de reportes colaborativos ponderados por antigüedad y reputación.

Proyecto correspondiente al **Proyecto Integral II (Generación, Refactorización y Optimización)** basado en el documento original [`FeastHook - Documento de Analisis y Diseno.pdf`](FeastHook%20-%20Documento%20de%20Analisis%20y%20Diseno.pdf) y ampliado en [`docs/analisis-diseno-v2.md`](docs/analisis-diseno-v2.md).

---

## Estado del proyecto y funcionalidades implementadas

- **Mapa interactivo sin API keys:** Leaflet `1.9.4` cargado en local dentro de `WebView`, marcadores accesibles con color + icono + texto (`RNF-09`) y vista en lista lateral sin conexión (`CL-31`).
- **Reportes y motor de consenso (`RN-01` a `RN-03`):** validación de geocerca (`150 m`), precisión (`50 m`), intervalo mínimo (`15 min`), desplazamiento imposible (`30 km/h`), decaimiento exponencial (`T½ = 20 min`), fiabilidad y filtrado de anómalos mediante mediana ponderada y MAD.
- **Votos, reputación asimétrica y planificador (`RN-04`, `CU-13`):** votos transaccionales con `SELECT ... FOR UPDATE`, corroboración de reportes sospechosos en `20 min`, actualización de reputación (`+0,05 / -0,15`) y ciclo automático cada `60 s`.
- **Promotor, favoritos, alertas y administración (`RN-05`):** edición de horarios y tramos sin solapes, alertas automáticas de discrepancia de precios y local vacío con campana de notificaciones, y panel de moderación para administradores.
- **Simulador de noche reproducible (`CU-12`, `RNF-11`):** reloj simulado (`RelojSimulado`) con semilla única para evaluar error medio y porcentaje de franjas correctas con perfiles honestos, trolls y ataques coordinados.

---

## Tecnologías utilizadas

| Parte | Tecnología |
| :--- | :--- |
| Lenguaje | Java 21 |
| Construcción | Maven |
| Interfaz gráfica | JavaFX 21 (`javafx-controls`, `javafx-fxml`, `javafx-web`) + CSS oscuro |
| Mapa | Leaflet `1.9.4` local en `WebView` + puente JavaScript-Java |
| Base de datos | MySQL 8.4 en Docker (puerto `3307`) |
| Acceso a datos | JDBC puro + HikariCP + `TransactionManager` manual |
| Seguridad | jBCrypt (coste `10`) |
| Serialización JSON | Gson `2.11.0` |
| Pruebas | JUnit 5 |

No se utilizan frameworks mágicos (ni Spring, ni JPA, ni Lombok): las dependencias se ensamblan explícitamente en [`AppContext`](src/main/java/com/feasthook/app/AppContext.java).

---

## Requisitos previos

- **JDK 21** obligatorio (con JDK 24+ falla `mvn javafx:run` porque JavaFX 21 requiere el módulo `jdk.jsobject`).
- **Maven 3.9** o superior.
- **Docker Desktop** abierto y en ejecución.

---

## Instalación y ejecución paso a paso

1. Clonar el repositorio y crear los archivos de credenciales locales a partir de las plantillas:

   ```powershell
   copy .env.example .env
   ```

   Edita `.env` con las contraseñas de MySQL y crea `config.local.properties` en la raíz del proyecto con la misma contraseña configurada en `MYSQL_PASSWORD`:

   ```properties
   db.password=tu_contraseña
   ```

2. Levantar la base de datos MySQL 8.4 en Docker (la primera ejecución crea la base `feasthook` y ejecuta `db/01-schema.sql` y `db/02-datos.sql`):

   ```powershell
   docker compose up -d
   ```

3. Ejecutar las pruebas unitarias (incluyendo la verificación `RNF-04` de 500 reportes en `< 200 ms`):

   ```powershell
   mvn test
   ```

4. Arrancar la aplicación de escritorio JavaFX:

   ```powershell
   mvn javafx:run
   ```

Si necesitas reiniciar la base de datos limpia con los datos iniciales de Sevilla:

```powershell
docker compose down -v
docker compose up -d
```

---

## Usuarios de prueba (contraseña para todos: `1234`)

| Rol | Alias | Correo electrónico | Reputación inicial |
| :--- | :--- | :--- | :---: |
| `ADMIN` | `admin` | `admin@feasthook.es` | `1.00` |
| `PROMOTOR` | `promotor_sevilla` | `promotor@feasthook.es` | `1.00` |
| `USUARIO` | `pablo` | `pablo@feasthook.es` | `1.00` |
| `USUARIO` | `lucia` | `lucia@feasthook.es` | `1.15` |
| `USUARIO` | `carlos` | `carlos@feasthook.es` | `0.95` |

> **Modo prueba (para probar cualquier día a cualquier hora):** Los 15 locales iniciales tienen horarios de **jueves a sábado**. Puedes pulsar **Entrar en Modo Prueba** en la pantalla de login (o activar **Modo prueba** en la barra superior del mapa) para simular un viernes por la noche con todos los locales abiertos y poder crear reseñas, votar y probar alertas al instante.

---

## Capturas de pantalla

> Espacios preparados en `docs/capturas/` para adjuntar capturas reales en la entrega final:

- `docs/capturas/01-login.png` — Pantalla de inicio de sesión y registro.
- `docs/capturas/02-mapa-y-ficha.png` — Mapa interactivo con marcadores accesibles y ficha del local.
- `docs/capturas/03-reportar-y-votos.png` — Diálogo rápido de reporte y lista anónima de reportes recientes.
- `docs/capturas/04-promotor-y-simulador.png` — Gestión de tramos horarios y simulador reproducible.

---

## Estructura del proyecto

```text
FeastHook/
├── db/
│   ├── 01-schema.sql                  # Esquema completo (13 tablas, FK, CHECK e índices)
│   └── 02-datos.sql                   # Usuarios, 15 locales de Sevilla, horarios y tramos
├── docs/
│   ├── analisis-diseno-v2.md          # Documento de Análisis y Diseño v2.0
│   ├── implementacion/
│   │   ├── refactorizaciones.md       # 3 refactorizaciones documentadas (R-01 a R-03)
│   │   └── optimizaciones.md          # 3 optimizaciones medidas antes/después (O-01 a O-03)
│   └── ia/
│       └── registro-ia-implementacion.md  # Tabla de uso de IA y valoración crítica
├── src/main/java/com/feasthook/
│   ├── app/                           # Main, AppContext y SesionActual
│   ├── config/                        # Carga de config.properties + config.local.properties
│   ├── excepcion/                     # Jerarquía ReglaNegocioException y PersistenciaException
│   ├── modelo/                        # Entidades, enums (NivelAforo...) y value objects
│   ├── persistencia/                  # Interfaces Repository + implementaciones Jdbc* y JdbcSupport
│   ├── servicio/                      # Reglas de negocio, consenso, planificador y simulador
│   ├── ui/                            # Controladores JavaFX y Navegador
│   └── util/                          # EventBus y RelojSimulado
├── src/main/resources/
│   ├── config.properties              # Parámetros configurables RN-01 a RN-05
│   ├── css/oscuro.css                 # Tema visual oscuro accesible
│   ├── fxml/                          # Vistas FXML
│   └── mapa/                          # mapa.html y Leaflet 1.9.4 en local
├── src/test/java/com/feasthook/
│   └── servicio/ConsensoServiceTest.java
├── docker-compose.yml
├── pom.xml
└── README.md
```

---

## Enlaces a la documentación

- [Documento de Análisis y Diseño v2.0](docs/analisis-diseno-v2.md)
- [Evidencias de Refactorización (Fase 7)](docs/implementacion/refactorizaciones.md)
- [Evidencias de Optimización y mediciones (Fase 8)](docs/implementacion/optimizaciones.md)
- [Registro de uso de IA en la implementación](docs/ia/registro-ia-implementacion.md)

---

## Pruebas y Calidad (Proyecto Integral III)

### Requisitos previos
- **JDK 21+** (el proyecto compila con `--release 21`; para `mvn javafx:run` se requiere JDK 21 por `jdk.jsobject`).
- **Maven 3.9+** (en local también puede usarse el Maven incluido en IntelliJ).
- Para las pruebas automatizadas **no se requiere Docker ni MySQL**, ya que la prueba de integración utiliza una base de datos **H2 en memoria**.

### Comandos de pruebas, cobertura y análisis estático

```powershell
# Ejecutar toda la suite (unitarias JUnit 5, Mockito e integración H2) y generar JaCoCo
mvn test

# Ejecutar solo una clase de prueba concreta
mvn test -Dtest=ConsensoServiceTest
mvn test -Dtest=FlujoCompletoIntegrationTest

# Abrir el informe de cobertura JaCoCo en el navegador
start target\site\jacoco\index.html

# Ejecutar análisis estático con Checkstyle (google_checks.xml)
mvn checkstyle:check
```

### Informes de calidad y seguridad

- [Estrategia y casos de prueba (Bloque 1)](docs/01_estrategia_pruebas.md)
- [Informe de cobertura JaCoCo (Bloque 2C)](docs/03_informe_cobertura.md) · [Instantánea HTML](docs/jacoco/index.html)
- [Informe de calidad, depuración y análisis estático (Bloque 3)](docs/04_informe_calidad_y_depuracion.md)
- [Informe de auditoría básica de seguridad (Bloque 4)](docs/05_informe_auditoria_seguridad.md)
- [Registro de uso de IA (Proyecto III)](docs/06_registro_uso_ia.md)
- [Documento consolidado de entrega para Classroom](docs/ENTREGA_PROYECTO_III_FeastHook_Pablo_Miranda.md)
