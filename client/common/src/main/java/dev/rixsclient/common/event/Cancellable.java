package dev.rixsclient.common.event;

/** Evento que um ouvinte pode cancelar (o jogo deixa de fazer a ação original). */
public abstract class Cancellable extends Event {
    private boolean cancelled;

    public final boolean isCancelled() {
        return cancelled;
    }

    public final void cancel() {
        cancelled = true;
    }
}
