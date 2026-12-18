package dev.nimbus.setting;

import java.util.Locale;

import com.google.gson.JsonObject;

public class NumberSetting extends Setting {
    public final double min;
    public final double max;
    public final double step;
    public final String suffix;
    private double value;

    public NumberSetting(String name, double def, double min, double max, double step, String suffix) {
        super(name);
        this.min = min;
        this.max = max;
        this.step = step;
        this.suffix = suffix;
        this.value = def;
    }

    public double get() {
        return value;
    }

    public float getF() {
        return (float) value;
    }

    public int getInt() {
        return (int) Math.round(value);
    }

    public void set(double v) {
        if (!Double.isFinite(v)) return;
        v = Math.max(min, Math.min(max, v));
        if (step > 0) {
            v = Math.round((v - min) / step) * step + min;
        }
        value = Math.max(min, Math.min(max, v));
    }

    public double fraction() {
        return (value - min) / (max - min);
    }

    public String display() {
        int decimals = step >= 1 ? 0 : step >= 0.1 ? 1 : step >= 0.01 ? 2 : 3;
        return String.format(Locale.ROOT, "%." + decimals + "f", value) + suffix;
    }

    @Override
    public void save(JsonObject out) {
        out.addProperty(name, value);
    }

    @Override
    public void load(JsonObject in) {
        if (in.has(name)) {
            try {
                set(in.get(name).getAsDouble());
            } catch (Exception ignored) {
            }
        }
    }
}

