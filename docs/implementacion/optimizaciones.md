# Optimizaciones realizadas — FeastHook (Fase 8)

Documento técnico correspondiente a la Fase 8 del proyecto **FeastHook**, sobre la rama `perf/optimizacion`. Incluye las tres intervenciones de optimización realizadas, con mediciones reales **antes y después** mediante `System.nanoTime()` y conteo exacto de consultas al repositorio, así como la verificación del requisito no funcional **RNF-04** (`< 200 ms` para 500 reportes).

---

## Metodología de medición

Se diseñaron pruebas comparativas sobre las instancias reales de `ReporteService`, `LocalService` y `ConsensoService` con:
- **15 locales activos** y sus horarios semanales cargados.
- **500 reportes recientes** de **40 autores distintos** dentro de la ventana operativa `t_max = 90 min`.
- Calentamiento previo del JIT (`warmup`) seguido de series de **100 llamadas** (O-01), **50 refrescos de filtro** (O-02) y **1.000 ejecuciones de consenso** (O-03) cronometradas con `System.nanoTime()`.

---

## O-01 · Carga en lote de reputaciones en `ReporteService` (eliminación de consultas N+1)

**Archivos afectados:**
- `src/main/java/com/feasthook/persistencia/UsuarioRepository.java`
- `src/main/java/com/feasthook/persistencia/jdbc/JdbcUsuarioRepository.java`
- `src/main/java/com/feasthook/servicio/ReporteService.java`

### 1. Problema detectado y medición inicial (ANTES)

En `ReporteService.cargarReputaciones(List<Reporte>)`, por cada autor distinto presente en los reportes recientes de un local se lanzaba una consulta individual `SELECT ... FROM usuario WHERE id = ?`:

```java
// ANTES en ReporteService.java
private Map<Long, Reputacion> cargarReputaciones(List<Reporte> reportes) {
    Map<Long, Reputacion> mapa = new HashMap<>();
    for (Reporte r : reportes) {
        Long uid = r.getUsuarioId();
        if (uid != null && !mapa.containsKey(uid)) {
            usuarioRepository.buscarPorId(uid)
                    .ifPresent(u -> mapa.put(uid, u.getReputacion()));
        }
    }
    return mapa;
}
```

**Medición inicial (ANTES):**
- En 100 recálculos sobre 500 reportes con 40 autores distintos: **`4.000` consultas a `UsuarioRepository` (`40` por llamada)** y **`60,094 ms`** de sobrecarga en memoria (a lo que en producción se suma la latencia de red/BD de 40 viajes SQL extra por local).

### 2. Propuesta de la IA y criterio aplicado

La IA propuso inicialmente mantener una caché global en memoria de reputaciones de usuarios para no consultar nunca a `usuario`. Se **descartó** esa caché persistente porque las reputaciones cambian en tiempo real al resolver reportes o recibir votos de otros usuarios, lo que podría dejar datos obsoletos durante un cálculo de consenso (`RN-02`).

Se optó por **carga en lote en 1 única consulta SQL** (`SELECT id, reputacion FROM usuario WHERE id IN (?, ?, ...)`), obteniendo siempre reputaciones frescas de la base de datos en un solo viaje.

### 3. Solución aplicada finalmente (DESPUÉS)

Nuevo método en `UsuarioRepository` e implementado en `JdbcUsuarioRepository` reutilizando `JdbcSupport`:

```java
// DESPUÉS en JdbcUsuarioRepository.java
@Override
public Map<Long, Reputacion> reputacionesPorIds(Collection<Long> usuarioIds) {
    if (usuarioIds == null || usuarioIds.isEmpty()) {
        return Collections.emptyMap();
    }
    List<Long> idsUnicos = new ArrayList<>(new LinkedHashSet<>(usuarioIds));
    idsUnicos.removeIf(id -> id == null);
    if (idsUnicos.isEmpty()) {
        return Collections.emptyMap();
    }
    String placeholders = String.join(", ", Collections.nCopies(idsUnicos.size(), "?"));
    String sql = "SELECT id, reputacion FROM usuario WHERE id IN (" + placeholders + ")";
    // ... consulta única con JdbcSupport y volcado a HashMap<Long, Reputacion>
}
```

Uso en `ReporteService.java`:

```java
private Map<Long, Reputacion> cargarReputaciones(List<Reporte> reportes) {
    if (reportes == null || reportes.isEmpty()) {
        return Map.of();
    }
    Set<Long> ids = new HashSet<>();
    for (Reporte r : reportes) {
        if (r.getUsuarioId() != null) {
            ids.add(r.getUsuarioId());
        }
    }
    return ids.isEmpty() ? Map.of() : usuarioRepository.reputacionesPorIds(ids);
}
```

### 4. Medición final y justificación (DESPUÉS)

- **DESPUÉS (100 llamadas):** **`100` consultas en total (`1` única consulta por recálculo)** y **`47,644 ms`** en memoria.
- **Mejora:** reducción del **97,5 %** en número de consultas SQL (de `N` a `1`) sin sacrificar consistencia transaccional ni traer columnas innecesarias como `password_hash`.

---

## O-02 · Caché de horarios por local con invalidación al editar (`LocalService` + `PromotorService`)

**Archivos afectados:**
- `src/main/java/com/feasthook/persistencia/HorarioRepository.java`
- `src/main/java/com/feasthook/persistencia/jdbc/JdbcHorarioRepository.java`
- `src/main/java/com/feasthook/servicio/LocalService.java`
- `src/main/java/com/feasthook/servicio/PromotorService.java`
- `src/main/java/com/feasthook/app/AppContext.java`

### 1. Problema detectado y medición inicial (ANTES)

Cada vez que se pintaba el mapa (`MapaController.pintarLocales`), se filtraban locales abiertos (`LocalService.filtrar`) o se ejecutaba el planificador cada 60 s (`Planificador.recalcularLocalesAbiertos`), `LocalService.estaAbierto(local, ahora)` ejecutaba una consulta individual:

```java
// ANTES en LocalService.java
public boolean estaAbierto(Local local, ZonedDateTime ahora) {
    List<Horario> horarios = horarioRepository.listarPorLocal(local.getId());
    return horarioService.estaAbierto(local, horarios, ahora);
}
```

**Medición inicial (ANTES):**
- Al comprobar qué locales estaban abiertos entre 15 locales durante 50 refrescos/filtrados: **`750` consultas a `HorarioRepository` (`15` consultas en cada refresco)** y **`1,057 ms`** en memoria.

### 2. Propuesta de la IA y criterio aplicado

Como primera alternativa se evaluó cargar todos los horarios en una consulta nueva dentro de cada llamada a `filtrar()`. Aunque reducía de 15 a 1 consulta, seguía lanzando lecturas SQL repetitivas cada vez que el usuario cambia filtros o el planificador realiza su ciclo cada 60 s, pese a que los horarios rara vez cambian durante una noche.

Se adoptó una **caché en memoria dentro de `LocalService`** inicializada en bloque mediante `horarioRepository.listarTodos()`, conectada a un callback `alModificarHorario` en `PromotorService` que llama a `localService.invalidarHorarios(localId)` cuando el promotor guarda o elimina un horario.

### 3. Solución aplicada finalmente (DESPUÉS)

- `JdbcHorarioRepository.listarTodos()` recupera todos los horarios en un solo `SELECT`.
- `LocalService` los agrupa una sola vez en `ConcurrentHashMap<Long, List<Horario>> horariosCache` y responde en memoria tanto en `estaAbierto(...)` como en `horarioVigente(...)`.
- En `AppContext`, `promotorService.alModificarHorario(localService::invalidarHorarios)` mantiene la caché siempre coherente.

### 4. Medición final y justificación (DESPUÉS)

- **DESPUÉS (50 refrescos desde caché en frío):** **`1` única consulta inicial `listarTodos()`** (0 consultas en los 49 refrescos siguientes) y **`0,879 ms`** en memoria.
- **Mejora:** reducción del **99,87 %** de las consultas SQL en ráfagas de refresco/filtrado sin riesgo de datos desactualizados cuando el promotor edita horarios.

---

## O-03 · Optimización de `ConsensoService` (atajo O(n) sin ordenar y buffers sin boxing) + prueba `RNF-04`

**Archivos afectados:**
- `src/main/java/com/feasthook/servicio/ConsensoService.java`
- `src/test/java/com/feasthook/servicio/ConsensoServiceTest.java`

### 1. Problema detectado y medición inicial (ANTES)

Al calcular el estado de un local con muchos reportes (`ConsensoService.calcular`), cada magnitud (`aforo`, `cola`, `precioEntrada`, `precioCopa`) creaba dos `ArrayList<Double>` temporales sin capacidad inicial ni reuso, `medianaPonderada` creaba otro `ArrayList<ParValorPeso>` y ordenaba toda la colección incluso cuando todos los valores coincidían (`min == max`), y `mad()` ordenaba una lista de `Double` empaquetados incluso cuando todas las desviaciones eran `0`.

**Medición inicial (ANTES, 1.000 ejecuciones de `ConsensoService.calcular` sobre 500 reportes):**
- Reportes con valores variados: **`156,037 ms`** totales (**`0,1560 ms/op`**).
- Reportes con valores uniformes (`min == max`): **`61,365 ms`** totales (**`0,0614 ms/op`**).

### 2. Propuesta de la IA y criterio aplicado

La IA propuso sustituir la ordenación por un algoritmo de selección ponderada `Quickselect` *in-place*. Se **descartó** por la complejidad extra para manejar empates exactos en `acumulado == mitad` (`(v_i + v_{i+1})/2`), innecesaria para tamaños de hasta ~500 reportes.

En su lugar se aplicaron tres mejoras limpias y seguras:
1. **Atajo `O(n)` en `medianaPonderada` / `calcularMedianaDesdeBuffer`:** si solo hay un peso positivo o `Double.compare(minVal, maxVal) == 0`, devuelve el valor al instante sin ordenar.
2. **Eliminación de listas intermedias y boxing en `calcular`:** `medianaDeActivos(...)` reutiliza un array `ParValorPeso[]` único de tamaño `activos.size()` para las cuatro magnitudes.
3. **Array primitivo `double[]` y atajo `maxDesv == 0.0` en `mad(...)`.**

### 3. Medición final y justificación (DESPUÉS)

- **DESPUÉS (1.000 ejecuciones sobre 500 reportes):**
  - Reportes con valores variados: **`140,543 ms`** totales (**`0,1405 ms/op`**, **-9,9 %**).
  - Reportes con valores uniformes: **`37,425 ms`** totales (**`0,0374 ms/op`**, **-39,0 %**).
- **Verificación continua `RNF-04`:** se añadió el test `cumpleRnf04QuinientosReportesEnMenosDe200Ms()` en `ConsensoServiceTest`, pasando sobradamente por debajo del umbral de `200 ms` (`mvn clean test`: 6/6 tests OK).

---

## Resumen comparativo global

| Intervención | Métrica medida | ANTES | DESPUÉS | Mejora |
| :--- | :--- | :--- | :--- | :--- |
| **O-01** Carga reputaciones en lote | Consultas SQL en 100 recálculos (40 usuarios) | `4.000` (`40`/op) | `100` (`1`/op) | **-97,5 %** consultas |
| **O-02** Caché horarios con invalidación | Consultas SQL en 50 refrescos (15 locales) | `750` (`15`/op) | `1` total (`0` en caché) | **-99,87 %** consultas |
| **O-03** Consenso sin boxing + atajo `O(n)` | Tiempo por 1.000 cómputos (500 reportes) | `156,04 ms` / `61,37 ms` | `140,54 ms` / `37,43 ms` | **-9,9 %** / **-39,0 %** tiempo |
