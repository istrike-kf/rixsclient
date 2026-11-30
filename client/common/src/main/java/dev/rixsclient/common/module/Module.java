package dev.rixsclient.common.module;

import dev.rixsclient.common.event.Event;
import dev.rixsclient.common.event.EventBus;
import dev.rixsclient.common.event.Listener;
import dev.rixsclient.common.event.Priority;
import dev.rixsclient.common.game.Game;
import dev.rixsclient.common.hud.HudElement;
import dev.rixsclient.common.setting.KeybindSetting;
import dev.rixsclient.common.setting.Setting;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Base de todo módulo. O módulo declara configurações no construtor e assina eventos em {@link
 * #onSubscribe()}; os ouvintes só existem enquanto o módulo está ligado.
 *
 * <p>Regra do projeto: nenhum módulo dá vantagem injusta (nada de reach, autoclicker, X-ray...).
 */
public abstract class Module {
    private final String id;
    private final Category category;
    private final String icon;
    private final boolean serverSensitive;
    private final List<Setting<?>> settings = new ArrayList<>();
    private final List<HudElement> hud = new ArrayList<>();
    private KeybindSetting toggleKey;
    private final boolean enabledByDefault;
    private boolean enabled;
    private EventBus bus;
    protected Game game;

    protected Module(
            String id,
            Category category,
            String icon,
            boolean enabledByDefault,
            boolean serverSensitive) {
        this.id = id;
        this.category = category;
        this.icon = icon;
        this.enabledByDefault = enabledByDefault;
        this.serverSensitive = serverSensitive;
        this.toggleKey = new KeybindSetting("toggleKey", KeybindSetting.NONE);
    }

    public final String id() {
        return id;
    }

    public final String nameKey() {
        return "module." + id + ".name";
    }

    public final String descriptionKey() {
        return "module." + id + ".description";
    }

    public final Category category() {
        return category;
    }

    public final String icon() {
        return icon;
    }

    /** Pode ser desligado pelas regras de cada servidor. */
    public final boolean serverSensitive() {
        return serverSensitive;
    }

    public final boolean enabledByDefault() {
        return enabledByDefault;
    }

    public final boolean isEnabled() {
        return enabled;
    }

    /** Atalho padrão para ligar/desligar (chame no construtor). */
    protected final void defaultToggleKey(int key) {
        this.toggleKey = new KeybindSetting("toggleKey", key);
    }

    public final KeybindSetting toggleKey() {
        return toggleKey;
    }

    public final List<Setting<?>> settings() {
        return Collections.unmodifiableList(settings);
    }

    public final List<HudElement> hudElements() {
        return Collections.unmodifiableList(hud);
    }

    protected final <S extends Setting<?>> S setting(S s) {
        settings.add(s);
        return s;
    }

    protected final <H extends HudElement> H hud(H element) {
        hud.add(element);
        return element;
    }

    /** Chamado uma vez pelo gerenciador. */
    final void attach(EventBus bus, Game game) {
        this.bus = bus;
        this.game = game;
    }

    /** Liga ou desliga. Ligar registra os ouvintes; desligar remove todos. */
    public final void setEnabled(boolean on) {
        if (on == enabled || bus == null) {
            return;
        }
        enabled = on;
        if (on) {
            onSubscribe();
            onEnable();
        } else {
            bus.unregisterAll(this);
            onDisable();
        }
    }

    public final void toggle() {
        setEnabled(!enabled);
    }

    /** Assina eventos (chamado ao ligar). */
    protected <E extends Event> void on(Class<E> type, Listener<? super E> listener) {
        bus.register(this, type, Priority.NORMAL, listener);
    }

    protected <E extends Event> void on(
            Class<E> type, Priority priority, Listener<? super E> listener) {
        bus.register(this, type, priority, listener);
    }

    protected void onSubscribe() {}

    protected void onEnable() {}

    protected void onDisable() {}
}
