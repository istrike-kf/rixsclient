package dev.rixsclient.common.module;

import dev.rixsclient.common.event.ErrorHandler;
import dev.rixsclient.common.event.Event;
import dev.rixsclient.common.event.EventBus;
import dev.rixsclient.common.event.Events;
import dev.rixsclient.common.game.Game;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.LongSupplier;

/**
 * Guarda os módulos, liga/desliga por tecla e aplica o isolamento de falhas: se um módulo lançar 3
 * exceções em 10 segundos, ele é desligado sozinho, o jogador é avisado e o erro vai para o log. O
 * jogo nunca fecha por culpa de um módulo.
 */
public final class ModuleManager implements ErrorHandler {
    public static final int MAX_ERRORS = 3;
    public static final long WINDOW_MS = 10_000;

    private final Map<String, Module> modules = new LinkedHashMap<>();
    private final Map<Module, Deque<Long>> errors = new HashMap<>();
    private final EventBus bus = new EventBus(this);
    private final Game game;
    private final LongSupplier clock;
    private final List<String> autoDisabled = new ArrayList<>();
    private Notifier notifier = (module, error) -> {};

    /** Avisa a interface quando um módulo é desligado por erro. */
    public interface Notifier {
        void moduleDisabled(Module module, Throwable error);
    }

    public ModuleManager(Game game, LongSupplier clock) {
        this.game = game;
        this.clock = clock;
        // Atalhos de ligar/desligar dos módulos.
        bus.register(
                this,
                Events.KeyInput.class,
                e -> {
                    if (!e.pressed || e.inGui) {
                        return;
                    }
                    for (Module m : modules.values()) {
                        if (m.toggleKey().isBound() && m.toggleKey().get() == e.key) {
                            m.toggle();
                        }
                    }
                });
    }

    public void setNotifier(Notifier notifier) {
        this.notifier = notifier;
    }

    public EventBus bus() {
        return bus;
    }

    public void register(Module module) {
        if (modules.containsKey(module.id())) {
            throw new IllegalArgumentException("módulo repetido: " + module.id());
        }
        module.attach(bus, game);
        modules.put(module.id(), module);
    }

    public List<Module> all() {
        return Collections.unmodifiableList(new ArrayList<>(modules.values()));
    }

    public Module get(String id) {
        return modules.get(id);
    }

    /** Ids de módulos desligados por erro nesta sessão. */
    public List<String> autoDisabled() {
        return Collections.unmodifiableList(autoDisabled);
    }

    @Override
    public void onError(Object owner, Event event, Throwable error) {
        if (!(owner instanceof Module)) {
            game.log("ERROR", "Erro no Rixs Client: " + error);
            return;
        }
        Module module = (Module) owner;
        long now = clock.getAsLong();
        Deque<Long> times = errors.computeIfAbsent(module, m -> new ArrayDeque<>());
        times.addLast(now);
        while (!times.isEmpty() && now - times.peekFirst() > WINDOW_MS) {
            times.removeFirst();
        }
        game.log(
                "ERROR",
                "Módulo "
                        + module.id()
                        + " falhou em "
                        + event.getClass().getSimpleName()
                        + ": "
                        + error);
        if (times.size() >= MAX_ERRORS && module.isEnabled()) {
            module.setEnabled(false);
            times.clear();
            autoDisabled.add(module.id());
            notifier.moduleDisabled(module, error);
        }
    }
}
