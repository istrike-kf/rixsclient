package dev.rixsclient.common.setting;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Lista editável de textos (ex.: itens extras do contador). */
public final class ListSetting extends Setting<List<String>> {
    public ListSetting(String id, List<String> defaultValue) {
        super(id, Collections.unmodifiableList(new ArrayList<>(defaultValue)));
    }

    @Override
    protected List<String> sanitize(List<String> v) {
        return v == null ? defaultValue() : Collections.unmodifiableList(new ArrayList<>(v));
    }

    @Override
    public JsonElement toJson() {
        JsonArray a = new JsonArray();
        for (String s : get()) {
            a.add(new JsonPrimitive(s));
        }
        return a;
    }

    @Override
    public void fromJson(JsonElement json) {
        if (json == null || !json.isJsonArray()) {
            reset();
            return;
        }
        List<String> out = new ArrayList<>();
        for (JsonElement e : json.getAsJsonArray()) {
            if (e.isJsonPrimitive()) {
                out.add(e.getAsString());
            }
        }
        set(out);
    }
}
