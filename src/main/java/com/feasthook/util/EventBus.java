package com.feasthook.util;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;

/**
 * Bus de eventos sencillo (patrón observador) para comunicar servicios con la interfaz
 * sin que los servicios dependan de JavaFX.
 */
public class EventBus {

    private final Map<Class<?>, List<Consumer<?>>> suscriptores = new ConcurrentHashMap<>();

    public <T> void suscribir(Class<T> tipo, Consumer<T> oyente) {
        suscriptores.computeIfAbsent(tipo, k -> new CopyOnWriteArrayList<>()).add(oyente);
    }

    public <T> void desuscribir(Class<T> tipo, Consumer<T> oyente) {
        List<Consumer<?>> lista = suscriptores.get(tipo);
        if (lista != null) {
            lista.remove(oyente);
        }
    }

    @SuppressWarnings("unchecked")
    public <T> void publicar(T evento) {
        if (evento == null) {
            return;
        }
        List<Consumer<?>> lista = suscriptores.get(evento.getClass());
        if (lista == null) {
            return;
        }
        for (Consumer<?> oyente : lista) {
            ((Consumer<T>) oyente).accept(evento);
        }
    }
}
