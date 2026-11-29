package dev.rixsclient.common.setting;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;

/** Tecla (código do LWJGL). 0 = sem tecla. Valores negativos = botões do mouse (-100 - botão). */
public final class KeybindSetting extends Setting<Integer> {
    public static final int NONE = 0;

    public KeybindSetting(String id, int defaultKey) {
        super(id, defaultKey);
    }

    public boolean isBound() {
        return get() != NONE;
    }

    @Override
    public JsonElement toJson() {
        return new JsonPrimitive(get());
    }

    @Override
    public void fromJson(JsonElement json) {
        if (json != null && json.isJsonPrimitive() && json.getAsJsonPrimitive().isNumber()) {
            set(json.getAsInt());
        } else {
            reset();
        }
    }
}
