package dev.rixsclient.common.setting;

import com.google.gson.JsonElement;
import java.util.function.BooleanSupplier;

/**
 * Configuração de um módulo, com valor padrão, botão de resetar e condição de visibilidade.
 *
 * @param <T> tipo do valor
 */
public abstract class Setting<T> {
    private final String id;
    private final T defaultValue;
    private T value;
    private BooleanSupplier visible = () -> true;

    protected Setting(String id, T defaultValue) {
        this.id = id;
        this.defaultValue = defaultValue;
        this.value = defaultValue;
    }

    public final String id() {
        return id;
    }

    /** Chave de tradução do nome: {@code module.<módulo>.<id>}, definida pelo módulo. */
    public String nameKey(String moduleId) {
        return "module." + moduleId + "." + id;
    }

    public T get() {
        return value;
    }

    public void set(T newValue) {
        this.value = sanitize(newValue);
    }

    public T defaultValue() {
        return defaultValue;
    }

    public void reset() {
        value = defaultValue;
    }

    /** Só mostra esta configuração quando a condição for verdadeira. */
    public Setting<T> visibleWhen(BooleanSupplier condition) {
        this.visible = condition;
        return this;
    }

    public boolean isVisible() {
        return visible.getAsBoolean();
    }

    /** Ajusta valores fora do permitido (por exemplo, número fora do intervalo). */
    protected T sanitize(T v) {
        return v == null ? defaultValue : v;
    }

    public abstract JsonElement toJson();

    /** Lê do JSON; valores inválidos voltam ao padrão em vez de quebrar a config inteira. */
    public abstract void fromJson(JsonElement json);
}
