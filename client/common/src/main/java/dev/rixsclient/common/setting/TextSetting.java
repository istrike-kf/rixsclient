package dev.rixsclient.common.setting;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;

public final class TextSetting extends Setting<String> {
    private final int maxLength;

    public TextSetting(String id, String defaultValue, int maxLength) {
        super(id, defaultValue);
        this.maxLength = maxLength;
    }

    public int maxLength() {
        return maxLength;
    }

    @Override
    protected String sanitize(String v) {
        if (v == null) {
            return defaultValue();
        }
        return v.length() > maxLength ? v.substring(0, maxLength) : v;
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
