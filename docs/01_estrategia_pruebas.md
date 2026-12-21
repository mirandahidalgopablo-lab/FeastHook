# Estrategia de Pruebas — FeastHook (Bloque 1)

**Proyecto:** FeastHook (Java 21, JavaFX 21, MySQL 8.4 / JDBC)  
**Alumno:** Pablo Miranda  
**Módulo:** Proyecto Integral III — Pruebas y detección de errores (DAIA, Curso 2026/27)  
**Rama de trabajo:** `feat/proyecto-iii-pruebas`

---

## 1. Funcionalidades seleccionadas y reglas de negocio

Para cubrir el núcleo crítico de FeastHook (reglas `RN-01` a `RN-05`), se seleccionan **3 funcionalidades principales** reales implementadas en `com.feasthook.servicio` y `com.feasthook.modelo`:

### F1. Emisión de reportes y validación anti-abuso (`RN-01` y `RN-03`)
Clases principales: [`ReporteService`](../src/main/java/com/feasthook/servicio/ReporteService.java), [`GeocercaService`](../src/main/java/com/feasthook/servicio/GeocercaService.java), [`HorarioService`](../src/main/java/com/feasthook/servicio/HorarioService.java), [`ValidadorAcceso`](../src/main/java/com/feasthook/servicio/ValidadorAcceso.java).

Reglas de negocio reales verificadas en código:
- **RN-01.1 (Geocerca):** la distancia Haversine entre la posición declarada y el local debe ser `<= 150 m` (`geocerca.radio`). No se almacena la coordenada del usuario, solo `distancia_m` (`RNF-02`).
- **RN-01.2 (Precisión):** la precisión GPS declarada debe cumplir `0 <= precision <= 50 m` (`geocerca.precisionMax`).
- **RN-01.3 (Horario operativo):** fuera del modo prueba, el local debe estar abierto según su horario de la noche operativa (`18:00` a `07:59`, `RN-05.1`), contemplando horarios que cruzan medianoche.
- **RN-01.4 (Intervalo mínimo):** deben transcurrir al menos `15 min` (`reporte.intervaloMin`) entre dos reportes del mismo usuario al mismo local.
- **RN-01.5 (Desplazamiento imposible):** la velocidad entre dos reportes consecutivos en locales distintos no puede superar `30 km/h` (`reporte.velMaxKmh`).
- **RN-01.6 (Permisos):** solo cuentas `ACTIVA` con rol distinto de `PROMOTOR` pueden emitir reportes o votar (`ValidadorAcceso`).
- **Rangos de datos (`CL-01`, `CL-02`, `E-06`):** debe indicarse al menos una magnitud; `nivelAforo` en `[1, 5]`, `colaMin` en `[0, 240]`, `precioEntrada` y `precioCopa` en `[0, 100]` €.
- **RN-03 (Detección de anomalías):** con `< 5` autores distintos recientes, un reporte se marca `SOSPECHOSO` si la reputación del autor es `< 0,50`; con `>= 5`, se aplica mediana ponderada + MAD con tolerancias mínimas `δ` (`aforo=1`, `cola=10 min`, `entrada=3 €`).

### F2. Motor de consenso y fiabilidad (`RN-02`)
Clases principales: [`ConsensoService`](../src/main/java/com/feasthook/servicio/ConsensoService.java), [`Reporte`](../src/main/java/com/feasthook/modelo/Reporte.java).

Reglas de negocio reales verificadas en código:
- Decaimiento exponencial temporal: $w(t) = 2^{-t / T_{1/2}}$ con $T_{1/2} = 20$ min; si $t > 90$ min (`tMaxMin`), el peso es `0.0`.
- Fiabilidad: $F = 1 - e^{-S / k}$ con $k = 3.0$; si $S \le 0$, $F = 0.0$.
- Solo los reportes en estado `VALIDO` o `CONSENSUADO` participan en el consenso (`Reporte.cuentaParaConsenso()`).
- Umbral de publicación: si el peso total efectivo $S < 1.5$ (`sMin`), el estado se marca como insuficiente (`suficiente() == false`).
- Redondeo de salida: aforo acotado a `[1, 5]`, cola a múltiplos de `5 min` y precios a pasos de `0,50 €`.
- Rendimiento (`RNF-04`): 500 reportes procesados en `< 200 ms`.

### F3. Votación, reputación asimétrica y alertas/tramos (`RN-04` y `RN-05`)
Clases principales: [`VotoService`](../src/main/java/com/feasthook/servicio/VotoService.java), [`ReputacionService`](../src/main/java/com/feasthook/servicio/ReputacionService.java), [`Reputacion`](../src/main/java/com/feasthook/modelo/Reputacion.java), [`TramoPrecioService`](../src/main/java/com/feasthook/servicio/TramoPrecioService.java), [`AlertaService`](../src/main/java/com/feasthook/servicio/AlertaService.java), [`AuthService`](../src/main/java/com/feasthook/servicio/AuthService.java).

Reglas de negocio reales verificadas en código:
- **RN-04.1 / RN-04.2 (Reputación):** valor siempre en `[0.10, 2.00]` (`INICIAL = 1.00`); premio `+0.05` al pasar a `CONSENSUADO` y castigo `-0.15` al pasar a `DESCARTADO`, con registro de auditoría en `cambio_reputacion`.
- **RN-04.3 / RN-04.4 / RN-04.5 (Votos):** prohibido votar reporte propio (`OperacionNoPermitidaException`), reportes caducados (`edad >= 90 min`) o ya resueltos (`CONSENSUADO`/`DESCARTADO`), voto duplicado (`VotoDuplicadoException`), límite `20 votos/noche` (`LimiteVotosException`), y presencia obligatoria en geocerca. Un reporte `VALIDO` pasa a `DESCARTADO` cuando su saldo ponderado `<= -2.0`; un `SOSPECHOSO` pasa a `CONSENSUADO` con `2` confirmaciones en `20 min`.
- **RN-05.2 (Tramos de precio):** sin solapes, dentro del horario del local, precio `>= 0`, consumiciones `>= 0`, hora inicio `!=` hora fin, y editable solo por el `PROMOTOR` asignado.
- **RN-05.3 / RN-05.4 (Alertas):** `DISCREPANCIA_PRECIO` con `>= 3` autores distintos en los últimos `60 min` reportando `entrada >= oficial * 1.10` y dispersión `<= 10 %`; `LOCAL_VACIO` con aforo `<= 1`, cola `0` (o nula) y fiabilidad `>= 0.70`.

---

## 2. Tabla de casos de prueba diseñados

| ID | Funcionalidad | Tipo | Entrada / situación | Resultado esperado |
| :--- | :--- | :--- | :--- | :--- |
| CP-01 | F1 · Emisión de reportes (`RN-01.1`, `RN-01.2`) | Positivo | Usuario `ACTIVA` con rol `USUARIO`, local abierto, posición a `0 m` y precisión `15 m`, `DatosReporte(4, 15, 12.00, 8.00)` | Devuelve distancia `0.0 m`, reporte persistido en estado `VALIDO` (con reputación `>= 0.50`) y se dispara recálculo + evento |
| CP-02 | F1 · Geocerca y precisión (`RN-01.1`, `RN-01.2`) | Límite | Posición a exactamente `150 m` y precisión `50 m` vs. precisión `50.1 m` y precisión `-1 m` | `50 m` es aceptada; `50.1 m` y `-1 m` lanzan `PrecisionInsuficienteException`; `> 150 m` lanza `FueraDeGeocercaException` |
| CP-03 | F1 · Validación de datos de reporte (`CL-01`, `CL-02`) | Negativo | `DatosReporte` nulo, todos los campos nulos, aforo `0` o `6`, cola `-1` o `241`, precio `-0.01` o `100.01` | Lanza `DatoInvalidoException` antes de consultar repositorios ni persistir |
| CP-04 | F1 · Desplazamiento imposible (`RN-01.5`) | Negativo | Dos reportes en locales distintos separados `~2 km` con solo `60 s` de diferencia (y en el mismo instante `0 s`) | Lanza `DesplazamientoImposibleException` al superar `30 km/h` o desplazarse en `<= 0 s` |
| CP-05 | F1 · Intervalo mínimo y local cerrado (`RN-01.3`, `RN-01.4`) | Negativo | Emisión a un local fuera de horario (sin modo prueba); o segundo reporte al mismo local `14 min` después del anterior | Lanza `LocalCerradoException` si está cerrado; lanza `IntervaloMinimoException` si `< 15 min` |
| CP-06 | F1 · Control de acceso por rol y estado (`RN-01.6`) | Negativo | Usuario `null`, usuario con estado `SUSPENDIDA` o usuario con rol `PROMOTOR` intenta emitir reporte o votar | Lanza `OperacionNoPermitidaException` (`null`/`PROMOTOR`) o `CuentaSuspendidaException` (`SUSPENDIDA`) |
| CP-07 | F1 · Corroboración y detección de anomalías (`RN-03`) | Positivo / Límite | Menos de `5` autores y reputación `0.49` vs. `0.50`; y `>= 5` autores con un reporte de cola extrema o precio extremo | `0.49` entra como `SOSPECHOSO` y `0.50` como `VALIDO`; valores fuera de `max(3*MAD, δ)` se marcan `SOSPECHOSO` |
| CP-08 | F2 · Decaimiento temporal y fiabilidad (`RN-02`) | Límite | Edad `0`, `10`, `20`, `45`, `90` y `91` min; edad negativa (`-5 min`); `pesoTotal = 0`, `-1` y `9.7` | Pesos `1.00`, `0.71`, `0.50`, `0.21`, `0.044`, `0.0`; edad negativa se acota a `1.0`; fiabilidad `0.0` para `<= 0` |
| CP-09 | F2 · Mediana ponderada y entradas inválidas (`RN-02`) | Negativo / Límite | Listas vacías, `null`, distinto tamaño o todos los pesos `<= 0`; lista con 1 elemento y con empate exacto en la mitad | Lanza `IllegalArgumentException` en entradas inválidas; con empate exacto devuelve la media de los dos valores centrales |
| CP-10 | F2 · Exclusión de reportes no válidos (`RN-02`) | Negativo | Lista con reportes `SOSPECHOSO` y `DESCARTADO` mezclados con `VALIDO` y `CONSENSUADO` | Solo los `VALIDO` y `CONSENSUADO` cuentan en `pesoTotal`, `nReportes` y medianas |
| CP-11 | F3 · Reputación acotada y asimétrica (`RN-04.1`, `RN-04.2`) | Límite / Negativo | Construcción fuera de `[0.10, 2.00]` o `null`; aplicar `+0.05` desde `1.98` y `-0.15` desde `0.20` | Lanza `IllegalArgumentException` en valores inválidos; recorta a `2.00` y `0.10` respectivamente |
| CP-12 | F3 · Votación: reglas de rechazo (`RN-04.3`, `RN-04.5`) | Negativo | Votar reporte propio, caducado (`90 min`), ya `CONSENSUADO`/`DESCARTADO`, duplicado o alcanzando `20 votos/noche` | Lanza `OperacionNoPermitidaException`, `DatoInvalidoException`, `VotoDuplicadoException` o `LimiteVotosException` |
| CP-13 | F3 · Resolución de reporte por votos (`RN-04.4`) | Positivo | Votos en contra sobre un `VALIDO` hasta saldo `<= -2.0`; `2` confirmaciones en `<= 20 min` sobre un `SOSPECHOSO` | Pasa a `DESCARTADO` (castigo `-0.15`) o a `CONSENSUADO` (premio `+0.05`), actualiza reputación y dispara recálculo |
| CP-14 | F3 · Tramos de precio sin solapes (`RN-05.2`) | Negativo / Límite | Promotor distinto al asignado, precio negativo, tramo fuera de horario, tramo solapado, inicio igual a fin, o detección de huecos | Lanza `OperacionNoPermitidaException`, `DatoInvalidoException` o `SolapeTramoException`; `detectarHuecos` devuelve franjas vacías exactas |
| CP-15 | F3 · Alertas de discrepancia y local vacío (`RN-05.3`, `RN-05.4`) | Positivo / Límite | `3` autores reportando `entrada = 15.40 €` frente a oficial `14.00 €` (`+10 %` exacto); local con aforo `1`, cola `0`, `F = 0.70` | Debe abrir `DISCREPANCIA_PRECIO` y notificar favoritos (permite detectar imprecisión `double` en `14.0 * 1.10`); abre `LOCAL_VACIO` en `F = 0.70` |
| CP-16 | F3 · Autenticación y bloqueo por fuerza bruta (`RF-01`, `CL-12`) | Negativo / Seguridad | Alias `< 3`, email inválido, contraseña `< 8`, email/alias duplicado; `5` fallos seguidos de login | Rechaza con `DatoInvalidoException` (mensaje genérico); bloquea temporalmente `15 min` tras `5` fallos y desbloquea al expirar |
| CP-17 | Integración · Flujo completo JDBC + servicios | Integración | En H2 en memoria (sin tocar datos reales): usuario emite reporte -> votación de otros usuarios -> resolución -> cambio reputación -> recálculo y alerta `LOCAL_VACIO` con notificación a favorito | Transacciones `commit`/`rollback` reales coherentes, estados actualizados en BD, reputación ajustada y notificación persistida |
| CP-18 | F1 · Horario cruzando medianoche (`RN-05.1`) | Límite | Noche operativa a las `07:59` vs `08:00`; horario `23:30–06:00` evaluado a las `23:29`, `23:30`, `02:00`, `05:59` y `06:00` | `07:59` pertenece al día anterior y `08:00` al actual; intervalo semiabierto `[apertura, cierre)` |

---

## 3. Propuestas adicionales de IA y revisión crítica

Durante el diseño se evaluaron casos adicionales propuestos para evitar omisiones frecuentes:

| Propuesta evaluada | Decisión | Motivo |
| :--- | :---: | :--- |
| Precisión decimal en comparaciones de precios (`14.00 * 1.10 = 15.40` en IEEE 754) | **Añadida** (`CP-15`) | En `db/02-datos.sql` existen locales reales con tarifa oficial de `14.00 €`, `12.00 €` y `7.00 €`. Un error de coma flotante hace fallar el límite exacto del `+10 %`. |
| Voto con `edad == 90.0 min` exactos frente a `peso(90)` | **Añadida** (`CP-12`, `CP-08`) | `ConsensoService.peso` admite `t == 90` (`t > tMaxMin`), mientras que `VotoService.votar` rechaza `edad >= tMaxMin`. Son fronteras distintas que conviene fijar explícitamente. |
| Desplazamiento entre dos locales distintos con `segundos == 0` | **Añadida** (`CP-04`) | Evita una división por cero o comportamiento no controlado cuando dos peticiones llegan en el mismo segundo. |
| Validación de coordenadas con `Double.NaN`, `lat = 90.0001` y `lon = -180.0001` | **Añadida** (unitaria de `Coordenada`) | `Coordenada` es un value object crítico del cálculo Haversine; validar límites protege contra corrupción de distancias. |
| Pruebas de concurrencia multi-hilo reales contra `SELECT ... FOR UPDATE` en MySQL | **Descartada** (para suite automática) | Requiere un servidor MySQL activo (Docker) y puede ser no determinista en CI/local. Se sustituye por verificación de atomicidad con mocks de `TransactionManager` e integración secuencial con H2 en memoria. |
| Pruebas de interfaz gráfica JavaFX con TestFX | **Descartada** | El gestor de build no incluye TestFX ni entorno headless configurado y la lógica de negocio reside en `com.feasthook.servicio` y `com.feasthook.modelo`, donde el retorno de calidad es muy superior. |
| Pruebas del algoritmo interno de `BCrypt` | **Descartada** | Es una librería externa probada (`org.mindrot:jbcrypt`); basta comprobar que `AuthService` almacena un hash distinto de la contraseña y valida correctamente con `iniciarSesion`. |
| Prueba con `100 000` reportes para estrés extremo | **Descartada** | El requisito no funcional `RNF-04` especifica `500` reportes en `< 200 ms`, que ya queda cubierto sin ralentizar innecesariamente `mvn test`. |
