# Informe de Cobertura con JaCoCo — FeastHook (Bloque 2C)

**Herramienta:** JaCoCo `0.8.13` (`jacoco-maven-plugin`)  
**Comando ejecutado:** `mvn test` (informe generado en `target/site/jacoco/` y copiado en [`docs/jacoco/`](jacoco/index.html))  
**Resultado de la suite:** `36` pruebas ejecutadas, `0` fallos, `0` errores, `0` omitidas.

`[INSERTAR CAPTURA DEL INFORME JACOCO]`

---

## 1. Resumen global de métricas reales

| Ámbito | Instrucciones | Ramas | Líneas | Métodos |
| :--- | :---: | :---: | :---: | :---: |
| **Total del proyecto (125 clases)** | **34,7 %** (`7 012 / 20 206`) | **31,5 %** (`508 / 1 612`) | **34,8 %** (`1 581 / 4 547`) | **35,5 %** (`323 / 909`) |

> El porcentaje global incluye todos los controladores JavaFX (`com.feasthook.ui.*`), `Main`, `AppContext` y `SimuladorNoche`, que no se ejecutan en pruebas automatizadas sin entorno gráfico. En el núcleo de negocio (`servicio`, `modelo` y `persistencia.jdbc` implicados), la cobertura es significativamente mayor.

## 2. Métricas reales por clase relevante

| Clase | Instrucciones | Ramas | Líneas | Métodos |
| :--- | :---: | :---: | :---: | :---: |
| `com.feasthook.servicio.ValidadorAcceso` | 100,0 % | 100,0 % | 100,0 % | 100,0 % |
| `com.feasthook.servicio.DatosReporte` | 100,0 % | 100,0 % | 100,0 % | 100,0 % |
| `com.feasthook.servicio.ParametrosConsenso` | 100,0 % | — | 100,0 % | 100,0 % |
| `com.feasthook.servicio.GeocercaService` | 99,3 % | 94,4 % | 96,3 % | 100,0 % |
| `com.feasthook.servicio.ConsensoService` | 97,6 % | 81,6 % | 95,8 % | 95,2 % |
| `com.feasthook.servicio.VotoService` | 92,3 % | 81,3 % | 96,3 % | 50,0 % |
| `com.feasthook.servicio.HorarioService` | 92,0 % | 79,2 % | 89,2 % | 75,0 % |
| `com.feasthook.servicio.AlertaService` | 91,4 % | 65,4 % | 87,6 % | 83,3 % |
| `com.feasthook.servicio.AuthService` | 89,9 % | 70,5 % | 90,2 % | 85,7 % |
| `com.feasthook.servicio.ReputacionService` | 80,3 % | 41,7 % | 79,4 % | 75,0 % |
| `com.feasthook.servicio.TramoPrecioService` | 76,6 % | 49,0 % | 72,0 % | 60,0 % |
| `com.feasthook.servicio.ReporteService` | 72,7 % | 52,3 % | 74,1 % | 72,2 % |
| `com.feasthook.modelo.Coordenada` | 100,0 % | 100,0 % | 100,0 % | 100,0 % |
| `com.feasthook.modelo.Reputacion` | 100,0 % | 100,0 % | 100,0 % | 100,0 % |
| `com.feasthook.modelo.TramoPrecio` | 82,7 % | 87,5 % | 71,4 % | 63,2 % |
| `com.feasthook.modelo.Horario` | 78,2 % | 92,9 % | 63,3 % | 57,1 % |
| `com.feasthook.modelo.NivelAforo` | 84,1 % | 50,0 % | 72,0 % | 55,6 % |
| `com.feasthook.persistencia.jdbc.JdbcSupport` | 91,0 % | 100,0 % | 89,5 % | 100,0 % |
| `com.feasthook.persistencia.jdbc.JdbcCambioReputacionRepository` | 91,2 % | 75,0 % | 90,2 % | 100,0 % |
| `com.feasthook.persistencia.jdbc.JdbcVotoRepository` | 87,3 % | 66,7 % | 86,9 % | 100,0 % |
| `com.feasthook.persistencia.jdbc.TransactionManager` | 75,2 % | 58,3 % | 68,1 % | 85,7 % |
| `com.feasthook.persistencia.jdbc.JdbcReporteRepository` | 72,9 % | 50,0 % | 76,1 % | 66,7 % |
| `com.feasthook.persistencia.jdbc.JdbcUsuarioRepository` | 63,7 % | 50,0 % | 61,8 % | 69,6 % |

---

## 3. Interpretación crítica

- **Bien cubierto:** el núcleo de reglas de negocio (`ConsensoService`, `GeocercaService`, `ValidadorAcceso`, `HorarioService`, `VotoService`, `AuthService`, `AlertaService`, `Coordenada`, `Reputacion`) supera el `89–100 %` de instrucciones gracias a la combinación de pruebas unitarias, pruebas con Mockito y la prueba de integración en H2.
- **Ampliación realizada en esta fase:** tras el primer informe de JaCoCo se detectó que `TramoPrecioService` estaba al `0 %` y `AlertaService` no cubría `DISCREPANCIA_PRECIO` (`67,1 %`). Se añadió `ServiciosAdicionalesTest`, elevando `TramoPrecioService` al `76,6 %` y `AlertaService` al `91,4 %`.
- **Pendiente (con motivo justificado):**
  - `com.feasthook.ui.*` (`0 %`): controladores JavaFX dependientes del hilo gráfico (`WebView`, `FXML`).
  - `SimuladorNoche`, `Planificador`, `AdminService`, `PromotorService` (`0 %`): módulos secundarios de orquestación o administración que quedan fuera del núcleo prioritario `F1–F3`.

## 4. Limitaciones de la cobertura de código

Una cobertura alta en JaCoCo **solo indica qué líneas o ramas se han ejecutado**, no si las aserciones comprueban realmente el comportamiento correcto. Por ejemplo, `AlertaService` alcanza el `91,4 %` de instrucciones y, aun así, un caso límite concreto (`precioOficial = 14.00 €`, `reportado = 15.40 €`) **falla por error de precisión en coma flotante `double`** (`14.0 * 1.10 = 15.400000000000002`), lo que se demuestra y corrige en el Bloque 3A.
