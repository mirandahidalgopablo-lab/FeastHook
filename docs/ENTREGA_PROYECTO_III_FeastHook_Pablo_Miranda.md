# Entrega Proyecto Integral III — Pruebas y detección de errores

- **Proyecto:** FeastHook
- **Alumno:** Pablo Miranda
- **Módulo / entrega:** Proyecto Integral III — Pruebas y detección de errores (DAIA, Curso 2026/27)
- **Fecha:** Diciembre 2026
- **Repositorio GitHub:** https://github.com/mirandahidalgopablo-lab/FeastHook.git
- **Rama:** `feat/proyecto-iii-pruebas`

---

## Apartado 1. Estrategia y casos de prueba (Bloque 1)

Se seleccionaron 3 funcionalidades críticas (`F1` Emisión de reportes y anti-abuso `RN-01`/`RN-03`, `F2` Consenso y fiabilidad `RN-02`, y `F3` Votación, reputación, tramos y alertas `RN-04`/`RN-05`) y se diseñaron **18 casos de prueba** (`CP-01` a `CP-18`) documentados íntegramente en [`docs/01_estrategia_pruebas.md`](01_estrategia_pruebas.md), incluyendo casos positivos, negativos, límite y la revisión crítica de las propuestas de IA.

## Apartado 2. Pruebas automatizadas implementadas (Bloque 2A y 2B)

- **Configuración (`pom.xml`):** JUnit 5 (`5.10.2`), Mockito (`5.17.0`), H2 en memoria (`2.3.232`), JaCoCo (`0.8.13`) y Checkstyle (`3.6.0`).
- **Pruebas unitarias JUnit 5 (6 clases, 22 tests):** `ConsensoServiceTest` (existente, 6), `DominioModeloTest` (5), `ConsensoServiceAmpliadoTest` (5), `GeocercaServiceTest` (3), `HorarioServiceTest` (2), `ValidadorAccesoTest` (1).
- **Pruebas de aislamiento con Mockito (4 clases, 15 tests):** `ReporteServiceMockitoTest` (5), `AuthServiceMockitoTest` (3), `VotoServiceMockitoTest` (3) y `ServiciosAdicionalesTest` (4, incluyendo regresiones de `AlertaService` y `TramoPrecioService`).
- **Prueba de integración real (1 clase, 1 test completo):** `FlujoCompletoIntegrationTest` ejecutando servicios, `TransactionManager`, `EventBus` y repositorios JDBC reales sobre **H2 en memoria** (sin tocar MySQL ni datos reales).
- **Resultado final de `mvn test`:** **`38` pruebas ejecutadas, `0` fallos, `0` errores, `0` omitidas.**

## Apartado 3. Informe de cobertura con JaCoCo (Bloque 2C)

Detalle completo e instantánea HTML en [`docs/03_informe_cobertura.md`](03_informe_cobertura.md) y [`docs/jacoco/index.html`](jacoco/index.html).

- **Global (125 clases, incluyendo UI JavaFX y simulador):** Instrucciones **34,7 %** (`7 012 / 20 206`) · Ramas **31,5 %** (`508 / 1 612`) · Líneas **34,8 %** (`1 581 / 4 547`) · Métodos **35,5 %** (`323 / 909`).
- **Núcleo de negocio:** `ValidadorAcceso`, `Coordenada`, `Reputacion`, `DatosReporte` y `ParametrosConsenso` **100 %** · `GeocercaService` **99,3 %** · `ConsensoService` **97,6 %** · `VotoService` **92,3 %** · `HorarioService` **92,0 %** · `AlertaService` **91,4 %** · `AuthService` **89,9 %** · `ReputacionService` **80,3 %** · `TramoPrecioService` **76,6 %** · `ReporteService` **72,7 %**.

`[INSERTAR CAPTURA DEL INFORME JACOCO]`

## Apartado 4. Informe de calidad y depuración (Bloque 3)

Detalle completo en [`docs/04_informe_calidad_y_depuracion.md`](04_informe_calidad_y_depuracion.md).

- **3A (Bug real corregido):** error de precisión IEEE 754 en `AlertaService` (`14.0 * 1.10 = 15.400000000000002`), que impedía abrir alerta `DISCREPANCIA_PRECIO` en el límite exacto de `+10 %` sobre `14,00 €`. Reproducido con test fallando, corregido con `BigDecimal` y validado con test de regresión en verde.
- **3B (Análisis estático):** `SpotBugs 4.9.3.0` falló por incompatibilidad de ASM con runtime JDK 25 (`class file major version 69`). Se configuró y ejecutó `Checkstyle 3.6.0` (`google_checks.xml`) detectando `6 946` avisos (principalmente `IndentationCheck` `6 348` por estilo de 4 vs 2 espacios, `239` `LineLengthCheck` y `17` `NeedBracesCheck`).

`[INSERTAR CAPTURA DEL ANÁLISIS ESTÁTICO]`

## Apartado 5. Informe de auditoría de seguridad (Bloque 4)

Detalle completo y tabla de hallazgos en [`docs/05_informe_auditoria_seguridad.md`](05_informe_auditoria_seguridad.md).

- **Confirmado y corregido (Alta):** IDOR en `TramoPrecioService.eliminar` — ahora verifica pertenencia del tramo al `localId` autorizado antes de borrar (con test unitario).
- **Confirmado y corregido (Media):** ausencia de `.gitignore` — creado para evitar subir `.env`, `config.local.properties` y `target/`.
- **Documentados (Baja):** credenciales demo en `LoginController.alEntrarModoPrueba()` y escapado incompleto de comillas/color en `mapa.html`.
- **Falsos positivos descartados:** sin inyección SQL en repositorios JDBC (`PreparedStatement` en los 13 repositorios).

## Apartado 6. Registro de uso de IA

Documentado en [`docs/06_registro_uso_ia.md`](06_registro_uso_ia.md).

---

## Anexo. Guía breve para defender el trabajo

- **¿Por qué H2 en memoria para integración?** Permite ejecutar SQL y transacciones JDBC reales sin necesitar Docker ni arriesgar datos reales.
- **¿Por qué Mockito solo en ciertos servicios?** Para aislar repositorios, `TransactionManager` y `EventBus` al probar reglas de negocio (`ReporteService`, `VotoService`, `AuthService`, `AlertaService`, `TramoPrecioService`), sin mockear modelos puros (`Coordenada`, `Reputacion`, `ConsensoService`).
- **¿Qué demuestra el bug de `AlertaService`?** Que incluso con `> 90 %` de cobertura JaCoCo puede existir un bug real en un valor límite (`14.00 * 1.10`) si no se usa `BigDecimal` para dinero.
- **¿Qué demostró la auditoría de seguridad?** Que aunque las consultas SQL están bien parametrizadas, había un fallo real de autorización (`IDOR`) al eliminar tramos por ID sin comprobar el `localId`.
- **Commits realizados:** ver `git log --oneline` en la rama `feat/proyecto-iii-pruebas`.
