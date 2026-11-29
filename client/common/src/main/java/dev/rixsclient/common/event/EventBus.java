package dev.rixsclient.common.event;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Map;

/**
 * Barramento de eventos sem reflexão: cada tipo tem um array pronto de ouvintes, trocado por
 * inteiro ao registrar ou remover (cópia na escrita). Publicar é só percorrer o array.
 *
 * <p>Toda chamada fica dentro de try/catch: um ouvinte com erro nunca derruba o jogo; o erro vai
 * para o {@link ErrorHandler} com o "dono" do ouvinte (normalmente o módulo).
 */
public final class EventBus {
    private static final class Entry {
        final Object owner;
        final Listener<Event> listener;
        final Priority priority;

        Entry(Object owner, Listener<Event> listener, Priority priority) {
            this.owner = owner;
            this.listener = listener;
            this.priority = priority;
        }
    }

    private static final Entry[] EMPTY = new Entry[0];
    private static final Comparator<Entry> ORDER =
            (a, b) -> b.priority.ordinal() - a.priority.ordinal();

    private final Map<Class<?>, Entry[]> handlers = new HashMap<>();
    private final ErrorHandler errors;

    public EventBus(ErrorHandler errors) {
        this.errors = errors;
    }

    /**
     * Registra um ouvinte. O {@code owner} identifica quem registrou (para remover e para erros).
     */
    @SuppressWarnings("unchecked")
    public synchronized <E extends Event> void register(
            Object owner, Class<E> type, Priority priority, Listener<? super E> listener) {
        Entry[] current = handlers.getOrDefault(type, EMPTY);
        Entry[] next = Arrays.copyOf(current, current.length + 1);
        next[current.length] = new Entry(owner, (Listener<Event>) listener, priority);
        Arrays.sort(next, ORDER);
        handlers.put(type, next);
    }

    public <E extends Event> void register(
            Object owner, Class<E> type, Listener<? super E> listener) {
        register(owner, type, Priority.NORMAL, listener);
    }

    /** Remove todos os ouvintes de um dono. */
    public synchronized void unregisterAll(Object owner) {
        for (Map.Entry<Class<?>, Entry[]> e : new ArrayList<>(handlers.entrySet())) {
            ArrayList<Entry> kept = new ArrayList<>();
            for (Entry entry : e.getValue()) {
                if (entry.owner != owner) {
                    kept.add(entry);
                }
            }
            handlers.put(e.getKey(), kept.toArray(EMPTY));
        }
    }

    /** Publica um evento e devolve o mesmo objeto (útil para ler se foi cancelado). */
    public <E extends Event> E post(E event) {
        Entry[] list = handlers.get(event.getClass());
        if (list == null) {
            return event;
        }
        for (Entry entry : list) {
            try {
                entry.listener.handle(event);
            } catch (Throwable t) { // NOPMD: isolamento de falhas é o objetivo
                errors.onError(entry.owner, event, t);
            }
        }
        return event;
    }

    /** Quantos ouvintes existem para um tipo (testes e diagnóstico). */
    public synchronized int count(Class<? extends Event> type) {
        return handlers.getOrDefault(type, EMPTY).length;
    }
}
