# Informe de Calidad, Depuración y Análisis Estático — FeastHook (Bloque 3)

**Proyecto:** FeastHook (Java 21, JavaFX 21, Maven)  
**Alumno:** Pablo Miranda  
**Rama:** `feat/proyecto-iii-pruebas`

---

## 3A. Detección y corrección de error real (7 pasos)

**Defecto detectado:** error de precisión en coma flotante IEEE 754 al evaluar el umbral exacto del `+10 %` en alertas `DISCREPANCIA_PRECIO` de [`AlertaService`](../src/main/java/com/feasthook/servicio/AlertaService.java).

1. **Reproducir el error:** se añadió el test de regresión `alertaServiceDetectaDiscrepanciaExactaDelDiezPorCientoConPrecioCatorceEuros` en `ServiciosAdicionalesTest` usando el precio oficial real de *Club Amor de Dios* (`14.00 €`, `db/02-datos.sql`) y 3 reportes distintos de `15.40 €` (exactamente `+10 %`). Comando ejecutado:
   ```powershell
   mvn test -Dtest=ServiciosAdicionalesTest#alertaServiceDetectaDiscrepanciaExactaDelDiezPorCientoConPrecioCatorceEuros
   ```
2. **Recopilar contexto y mensaje de error real:**
   ```text
   Wanted but not invoked:
   alertaRepository.guardar(<any com.feasthook.modelo.Alerta>);
   However, there were exactly 2 interactions with this mock:
   alertaRepository.buscarActiva(4L, DISCREPANCIA_PRECIO);
   alertaRepository.buscarActiva(4L, LOCAL_VACIO);
   ```
3. **Analizar posibles causas sin modificar el código inicialmente:**
   - Filtros de ventana temporal o estado del reporte (`cuentaParaConsenso()`).
   - Error de redondeo `double` en `reportado >= precioOficial * precioFactor`.
   - Error en el cálculo de dispersión `(max - min) <= max * precioDiferenciaMax`.
4. **Identificar y verificar la causa real:** en `AlertaService.java` (líneas 123 y 143) se convertían valores `BigDecimal` monetarios a `double`. En IEEE 754, `14.0 * 1.10 = 15.400000000000002`, por lo que `15.40 >= 15.400000000000002` evaluaba a `false` y descartaba el reporte legítimo (también afecta a otros precios reales de Sevilla como `12.00 €` y `7.00 €`).
5. **Proponer la solución:** sustituir los campos `precioFactor`, `precioDiferenciaMax` y los cálculos monetarios de `evaluarDiscrepanciaPrecio` por `BigDecimal` con comparaciones exactas (`compareTo`).
6. **Aplicar la corrección:** refactorizado `AlertaService.java` manteniendo la firma pública y el test de regresión en `ServiciosAdicionalesTest.java`.
7. **Re-ejecutar las pruebas y verificar:** `mvn test` ejecutado con `38` pruebas, `0` fallos, `0` errores.

---

## 3B. Análisis estático del código

**Incidencia documentada con SpotBugs:** inicialmente se configuró `spotbugs-maven-plugin:4.9.3.0`, pero su dependencia `ASM 9.7.1` no soporta el bytecode de runtime del JDK 25 instalado en este equipo (`Unsupported class file major version 69`).

**Herramienta configurada y ejecutada:** **Checkstyle** (`maven-checkstyle-plugin:3.6.0`, reglas `google_checks.xml`), que analiza código fuente independientemente de la versión de JVM.

```powershell
mvn checkstyle:check
```

`[INSERTAR CAPTURA DEL ANÁLISIS ESTÁTICO]`

### Resumen real de hallazgos (`target/checkstyle-result.xml`)

Total de avisos (`WARN`): **`6 946`** (`failOnViolation=false`). Principales categorías:

| Regla Checkstyle | Avisos | Valoración crítica |
| :--- | :---: | :--- |
| `IndentationCheck` | `6 348` | **Falso positivo de configuración:** `google_checks.xml` exige sangrado de `2` espacios y FeastHook usa la convención estándar Java de `4` espacios. No se modifica el estilo masivamente para no contaminar el historial. |
| `LineLengthCheck` | `239` | **Mejora opcional:** líneas > `100` caracteres en mensajes o declaraciones; aceptable para la legibilidad actual del proyecto. |
| `CustomImportOrderCheck` | `113` | **Mejora opcional:** ordenación de imports respecto a Google Style. |
| `MissingJavadocMethodCheck` / `TypeCheck` | `98` / `65` | **Mejora opcional:** falta Javadoc en algunos métodos/clases internas y controladores. |
| `NeedBracesCheck` | `17` | **Hallazgo relevante de mantenibilidad:** sentencias `if` de una línea sin llaves `{}` que pueden inducir errores al ampliar bloques. Recomendado añadir llaves en futuras refactorizaciones. |
