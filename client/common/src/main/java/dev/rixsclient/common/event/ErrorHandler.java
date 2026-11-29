package dev.rixsclient.common.event;

/** Decide o que fazer quando um ouvinte lança uma exceção. */
public interface ErrorHandler {
    void onError(Object owner, Event event, Throwable error);
}
