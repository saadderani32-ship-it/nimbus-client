package dev.nimbus.setting;

import com.google.gson.JsonObject;

public class BoolSetting extends Setting {
    private boolean value;

    public BoolSetting(String name, boolean def) {
        super(name);
        this.value = def;
    }

    public boolean get() {
        return value;
    }

    public void set(boolean v) {
        this.value = v;
    }

    public void toggle() {
        this.value = !value;
    }

    @Override
    public void save(JsonObject out) {
        out.addProperty(name, value);
    }

    @Override
    public void load(JsonObject in) {
        if (in.has(name)) {
            try {
                value = in.get(name).getAsBoolean();
            } catch (Exception ignored) {
            }
        }
    }
}

