package dev.rixsclient.common.setting;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Grupo recolhível de configurações (o valor é "aberto ou fechado" na tela). */
public final class GroupSetting extends Setting<Boolean> {
    private final List<Setting<?>> children = new ArrayList<>();

    public GroupSetting(String id, Setting<?>... children) {
        super(id, false);
        Collections.addAll(this.children, children);
    }

    public List<Setting<?>> children() {
        return Collections.unmodifiableList(children);
    }

    @Override
    public void reset() {
        super.reset();
        for (Setting<?> s : children) {
            s.reset();
        }
    }

    @Override
    public JsonElement toJson() {
        JsonObject o = new JsonObject();
        for (Setting<?> s : children) {
            o.add(s.id(), s.toJson());
        }
        return o;
    }

    @Override
    public void fromJson(JsonElement json) {
        JsonObject o =
                json != null && json.isJsonObject() ? json.getAsJsonObject() : new JsonObject();
        for (Setting<?> s : children) {
            s.fromJson(o.get(s.id()));
        }
    }
}
