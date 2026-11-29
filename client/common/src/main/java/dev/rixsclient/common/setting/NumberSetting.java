package dev.rixsclient.common.setting;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;

/** Número com mínimo, máximo, passo e unidade (slider). */
public final class NumberSetting extends Setting<Double> {
    private final double min;
    private final double max;
    private final double step;
    private final String unit;

    public NumberSetting(
            String id, double defaultValue, double min, double max, double step, String unit) {
        super(id, defaultValue);
        this.min = min;
        this.max = max;
        this.step = step;
        this.unit = unit;
    }

    public double min() {
        return min;
    }

    public double max() {
        return max;
    }

    public double step() {
        return step;
    }

    public String unit() {
        return unit;
    }

    public int asInt() {
        return (int) Math.round(get());
    }

    public float asFloat() {
        return get().floatValue();
    }

    @Override
    protected Double sanitize(Double v) {
        if (v == null || v.isNaN()) {
            return defaultValue();
        }
        double clamped = Math.max(min, Math.min(max, v));
        if (step > 0) {
            clamped = min + Math.round((clamped - min) / step) * step;
            clamped = Math.max(min, Math.min(max, clamped));
        }
        // Evita 0.30000000000000004 na tela e no JSON.
        return Math.round(clamped * 1e6) / 1e6;
    }

    /** Fração de 0 a 1 (posição do slider). */
    public double fraction() {
        return max == min ? 0 : (get() - min) / (max - min);
    }

    public void setFraction(double f) {
        set(min + Math.max(0, Math.min(1, f)) * (max - min));
    }

    @Override
    public JsonElement toJson() {
        return new JsonPrimitive(get());
    }

    @Override
    public void fromJson(JsonElement json) {
        if (json != null && json.isJsonPrimitive() && json.getAsJsonPrimitive().isNumber()) {
            set(json.getAsDouble());
        } else {
            reset();
        }
    }
}
