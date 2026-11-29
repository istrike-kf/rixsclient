package dev.rixsclient.common.event;

/** Recebe um tipo de evento. É uma interface funcional: dá para usar lambda. */
public interface Listener<E extends Event> {
    void handle(E event);
}
