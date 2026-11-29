package dev.rixsclient.common.setting;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

/** Cor ARGB, com opção "chroma" (arco-íris animado). */
public final class ColorSetting extends Setting<Integer> {
    private boolean chroma;

    public ColorSetting(String id, int defaultArgb) {
        super(id, defaultArgb);
    }

    public boolean chroma() {
        return chroma;
    }

    public void setChroma(boolean chroma) {
        this.chroma = chroma;
    }

    /** Cor para desenhar agora (com chroma, muda com o tempo e com a posição x). */
    public int argb(long timeMillis, float x) {
        if (!chroma) {
            return get();
        }
        float hue = ((timeMillis % 4000) / 4000f + x / 600f) % 1f;
        int rgb = java.awt.Color.HSBtoRGB(hue, 0.8f, 1f) & 0xFFFFFF;
        return (get() & 0xFF000000) | rgb;
    }

    @Override
    public void reset() {
        super.reset();
        chroma = false;
    }

    @Override
    public JsonElement toJson() {
        JsonObject o = new JsonObject();
        o.addProperty("argb", String.format("#%08X", get()));
        o.addProperty("chroma", chroma);
        return o;
    }

    @Override
    public void fromJson(JsonElement json) {
        reset();
        if (json == null || !json.isJsonObject()) {
            return;
        }
        JsonObject o = json.getAsJsonObject();
        JsonElement argb = o.get("argb");
        if (argb != null && argb.isJsonPrimitive()) {
            String hex = argb.getAsString().replace("#", "");
            try {
                set((int) Long.parseLong(hex, 16));
            } catch (NumberFormatException e) {
                reset();
            }
        }
        JsonElement c = o.get("chroma");
        chroma = c != null && c.isJsonPrimitive() && c.getAsBoolean();
    }
}
