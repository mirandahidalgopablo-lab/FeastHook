package com.feasthook.servicio;

import com.feasthook.modelo.EstadoLocal;
import com.feasthook.modelo.Reporte;
import com.feasthook.modelo.Reputacion;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

/**
 * Motor de consenso puro (sin dependencias de repositorios) para RN-02 y RN-03.
 */
public class ConsensoService {

    private final ParametrosConsenso parametros;

    public ConsensoService(ParametrosConsenso parametros) {
        this.parametros = parametros;
    }

    public ParametrosConsenso getParametros() {
        return parametros;
    }

    // RN-02: w(t) = 2^(-t / T½) si t <= t_max; 0 si t > t_max
    public double peso(double edadMinutos) {
        if (edadMinutos > parametros.tMaxMin()) {
            return 0.0;
        }
        double edad = Math.max(0.0, edadMinutos);
        return Math.pow(2.0, -edad / parametros.vidaMediaMin());
    }

    // RN-02: F = 1 - e^(-S / k)
    public double fiabilidad(double pesoTotal) {
        if (pesoTotal <= 0.0) {
            return 0.0;
        }
        return 1.0 - Math.exp(-pesoTotal / parametros.k());
    }

    public double medianaPonderada(List<Double> valores, List<Double> pesos) {
        if (valores == null || pesos == null || valores.isEmpty() || valores.size() != pesos.size()) {
            throw new IllegalArgumentException("Las listas de valores y pesos deben tener el mismo tamaño y no estar vacías");
        }
        List<ParValorPeso> pares = new ArrayList<>();
        double totalPeso = 0.0;
        for (int i = 0; i < valores.size(); i++) {
            double p = pesos.get(i);
            if (p > 0.0) {
                pares.add(new ParValorPeso(valores.get(i), p));
                totalPeso += p;
            }
        }
        if (pares.isEmpty() || totalPeso <= 0.0) {
            throw new IllegalArgumentException("No hay pesos positivos para calcular la mediana ponderada");
        }
        pares.sort(Comparator.comparingDouble(ParValorPeso::valor));

        double mitad = totalPeso / 2.0;
        double acumulado = 0.0;
        for (int i = 0; i < pares.size(); i++) {
            acumulado += pares.get(i).peso();
            if (Math.abs(acumulado - mitad) < 1e-9 && i + 1 < pares.size()) {
                return (pares.get(i).valor() + pares.get(i + 1).valor()) / 2.0;
            }
            if (acumulado >= mitad) {
                return pares.get(i).valor();
            }
        }
        return pares.get(pares.size() - 1).valor();
    }

    // RN-03: desviación absoluta mediana (MAD) respecto a la mediana M
    public double mad(List<Double> valores, double mediana) {
        if (valores == null || valores.isEmpty()) {
            return 0.0;
        }
        List<Double> desviaciones = new ArrayList<>(valores.size());
        for (Double v : valores) {
            desviaciones.add(Math.abs(v - mediana));
        }
        Collections.sort(desviaciones);
        int n = desviaciones.size();
        if (n % 2 == 1) {
            return desviaciones.get(n / 2);
        }
        return (desviaciones.get(n / 2 - 1) + desviaciones.get(n / 2)) / 2.0;
    }

    public boolean esAnomalo(Reporte nuevo, List<Reporte> previos, Reputacion reputacionAutor, Instant ahora) {
        return esAnomalo(nuevo, previos, Collections.emptyMap(), reputacionAutor, ahora);
    }

    /**
     * RN-03: si hay >= nMin reportes válidos recientes de autores distintos, aplica mediana ponderada + MAD
     * con tolerancia mínima delta (evita MAD = 0). Si hay menos de nMin, marca como SOSPECHOSO si R < umbral.
     */
    public boolean esAnomalo(Reporte nuevo, List<Reporte> previos, Map<Long, Reputacion> reputaciones,
                             Reputacion reputacionAutor, Instant ahora) {
        List<ReporteConPeso> activos = new ArrayList<>();
        Set<Long> autoresDistintos = new HashSet<>();

        if (previos != null) {
            for (Reporte r : previos) {
                if (!r.cuentaParaConsenso()) {
                    continue;
                }
                double w = peso(r.edadMinutos(ahora));
                if (w <= 0.0) {
                    continue;
                }
                double rep = reputacionDe(r.getUsuarioId(), reputaciones);
                activos.add(new ReporteConPeso(r, w * rep));
                if (r.getUsuarioId() != null) {
                    autoresDistintos.add(r.getUsuarioId());
                }
            }
        }

        if (autoresDistintos.size() < parametros.nMin()) {
            return reputacionAutor != null && reputacionAutor.comoDouble() < parametros.umbralSospecha();
        }

        if (nuevo.getNivelAforo() != null && esMagnitudAnomala(
                nuevo.getNivelAforo().doubleValue(), activos,
                r -> r.getNivelAforo() != null ? r.getNivelAforo().doubleValue() : null,
                parametros.toleranciaAforo())) {
            return true;
        }
        if (nuevo.getColaMin() != null && esMagnitudAnomala(
                nuevo.getColaMin().doubleValue(), activos,
                r -> r.getColaMin() != null ? r.getColaMin().doubleValue() : null,
                parametros.toleranciaCola())) {
            return true;
        }
        if (nuevo.getPrecioEntrada() != null && esMagnitudAnomala(
                nuevo.getPrecioEntrada().doubleValue(), activos,
                r -> r.getPrecioEntrada() != null ? r.getPrecioEntrada().doubleValue() : null,
                parametros.toleranciaEntrada())) {
            return true;
        }
        return false;
    }

    private boolean esMagnitudAnomala(double valorNuevo, List<ReporteConPeso> activos,
                                      Function<Reporte, Double> extractor, double toleranciaMinima) {
        List<Double> valores = new ArrayList<>();
        List<Double> pesos = new ArrayList<>();
        Set<Long> autoresConDato = new HashSet<>();

        for (ReporteConPeso rp : activos) {
            Double v = extractor.apply(rp.reporte());
            if (v != null) {
                valores.add(v);
                pesos.add(rp.peso());
                if (rp.reporte().getUsuarioId() != null) {
                    autoresConDato.add(rp.reporte().getUsuarioId());
                }
            }
        }
        if (autoresConDato.size() < parametros.nMin()) {
            return false;
        }
        double mediana = medianaPonderada(valores, pesos);
        double desviacion = mad(valores, mediana);
        double limite = Math.max(3.0 * desviacion, toleranciaMinima);
        return Math.abs(valorNuevo - mediana) > limite;
    }

    /**
     * RN-03.3: comprueba si dos reportes comparten al menos una magnitud
     * y todas las magnitudes compartidas están dentro de la tolerancia δ.
     */
    public boolean dentroDeTolerancia(Reporte a, Reporte b) {
        if (a == null || b == null) {
            return false;
        }
        boolean algunaCompartida = false;
        if (a.getNivelAforo() != null && b.getNivelAforo() != null) {
            algunaCompartida = true;
            if (Math.abs(a.getNivelAforo() - b.getNivelAforo()) > parametros.toleranciaAforo()) {
                return false;
            }
        }
        if (a.getColaMin() != null && b.getColaMin() != null) {
            algunaCompartida = true;
            if (Math.abs(a.getColaMin() - b.getColaMin()) > parametros.toleranciaCola()) {
                return false;
            }
        }
        if (a.getPrecioEntrada() != null && b.getPrecioEntrada() != null) {
            algunaCompartida = true;
            double diff = Math.abs(a.getPrecioEntrada().doubleValue() - b.getPrecioEntrada().doubleValue());
            if (diff > parametros.toleranciaEntrada()) {
                return false;
            }
        }
        if (a.getPrecioCopa() != null && b.getPrecioCopa() != null) {
            algunaCompartida = true;
            double diff = Math.abs(a.getPrecioCopa().doubleValue() - b.getPrecioCopa().doubleValue());
            if (diff > parametros.toleranciaEntrada()) {
                return false;
            }
        }
        return algunaCompartida;
    }

    public EstadoLocal calcular(List<Reporte> reportes, Instant ahora) {
        return calcular(reportes, Collections.emptyMap(), ahora);
    }

    public EstadoLocal calcular(List<Reporte> reportes, Map<Long, Reputacion> reputaciones, Instant ahora) {
        if (reportes == null || reportes.isEmpty()) {
            return EstadoLocal.sinDatos(0.0, 0);
        }

        List<ReporteConPeso> activos = new ArrayList<>();
        double pesoTotal = 0.0;

        for (Reporte r : reportes) {
            if (!r.cuentaParaConsenso()) {
                continue;
            }
            double w = peso(r.edadMinutos(ahora));
            if (w <= 0.0) {
                continue;
            }
            double rep = reputacionDe(r.getUsuarioId(), reputaciones);
            double pesoEfectivo = w * rep;
            activos.add(new ReporteConPeso(r, pesoEfectivo));
            pesoTotal += pesoEfectivo;
        }

        if (pesoTotal < parametros.sMin()) {
            return EstadoLocal.sinDatos(pesoTotal, activos.size());
        }

        Integer nivelAforo = calcularAforo(activos);
        Integer colaMin = calcularCola(activos);
        BigDecimal precioEntrada = calcularPrecio(activos, true);
        BigDecimal precioCopa = calcularPrecio(activos, false);
        double f = fiabilidad(pesoTotal);

        return new EstadoLocal(nivelAforo, colaMin, precioEntrada, precioCopa, f, pesoTotal, activos.size());
    }

    private double reputacionDe(Long usuarioId, Map<Long, Reputacion> reputaciones) {
        if (reputaciones == null || usuarioId == null) {
            return 1.0;
        }
        Reputacion r = reputaciones.get(usuarioId);
        return r != null ? r.comoDouble() : 1.0;
    }

    private Integer calcularAforo(List<ReporteConPeso> activos) {
        List<Double> valores = new ArrayList<>();
        List<Double> pesos = new ArrayList<>();
        for (ReporteConPeso rp : activos) {
            if (rp.reporte().getNivelAforo() != null) {
                valores.add(rp.reporte().getNivelAforo().doubleValue());
                pesos.add(rp.peso());
            }
        }
        if (valores.isEmpty()) {
            return null;
        }
        int nivel = (int) Math.round(medianaPonderada(valores, pesos));
        return Math.max(1, Math.min(5, nivel));
    }

    private Integer calcularCola(List<ReporteConPeso> activos) {
        List<Double> valores = new ArrayList<>();
        List<Double> pesos = new ArrayList<>();
        for (ReporteConPeso rp : activos) {
            if (rp.reporte().getColaMin() != null) {
                valores.add(rp.reporte().getColaMin().doubleValue());
                pesos.add(rp.peso());
            }
        }
        if (valores.isEmpty()) {
            return null;
        }
        // RN-02: cola redondeada a pasos de 5 minutos
        double mediana = medianaPonderada(valores, pesos);
        return (int) (Math.round(mediana / 5.0) * 5);
    }

    private BigDecimal calcularPrecio(List<ReporteConPeso> activos, boolean esEntrada) {
        List<Double> valores = new ArrayList<>();
        List<Double> pesos = new ArrayList<>();
        for (ReporteConPeso rp : activos) {
            BigDecimal precio = esEntrada ? rp.reporte().getPrecioEntrada() : rp.reporte().getPrecioCopa();
            if (precio != null) {
                valores.add(precio.doubleValue());
                pesos.add(rp.peso());
            }
        }
        if (valores.isEmpty()) {
            return null;
        }
        // RN-02: precios redondeados a 0,50 €
        double mediana = medianaPonderada(valores, pesos);
        double redondeado = Math.round(mediana * 2.0) / 2.0;
        return BigDecimal.valueOf(redondeado).setScale(2, RoundingMode.HALF_UP);
    }

    private record ParValorPeso(double valor, double peso) {
    }

    private record ReporteConPeso(Reporte reporte, double peso) {
    }
}
