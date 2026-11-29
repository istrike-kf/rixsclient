package dev.rixsclient.common.setting;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/** Uma opção entre várias (ex.: estilo da mira). Os textos são chaves de tradução. */
public final class ModeSetting extends Setting<String> {
    private final List<String> modes;

    public ModeSetting(String id, String defaultValue, String... modes) {
        super(id, defaultValue);
        this.modes = Collections.unmodifiableList(Arrays.asList(modes));
        if (!this.modes.contains(defaultValue)) {
            throw new IllegalArgumentException("padrão fora das opções: " + defaultValue);
        }
    }

    public List<String> modes() {
        return modes;
    }

    public boolean is(String mode) {
        return get().equals(mode);
    }

    /** Vai para a próxima opção (volta ao início no fim). */
    public void cycle() {
        set(modes.get((modes.indexOf(get()) + 1) % modes.size()));
    }

    @Override
    protected String sanitize(String v) {
        return v != null && modes.contains(v) ? v : defaultValue();
    }

    @Override
    public JsonElement toJson() {
        return new JsonPrimitive(get());
    }

    @Override
    public void fromJson(JsonElement json) {
        set(json != null && json.isJsonPrimitive() ? json.getAsString() : null);
    }
}
