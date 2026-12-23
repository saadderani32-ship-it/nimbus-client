package dev.nimbus.setting;

import com.google.gson.JsonObject;

public final class StringSetting extends Setting {
    private String value;
    public final int maxLen;

    public StringSetting(String name, String def) { this(name, def, 64); }
    public StringSetting(String name, String def, int maxLen) {
        super(name);
        this.value = def == null ? "" : def;
        this.maxLen = Math.max(1, maxLen);
    }

    public String get() { return value; }
    public void set(String v) {
        if (v == null) v = "";
        if (v.length() > maxLen) v = v.substring(0, maxLen);
        this.value = v;
    }

    @Override
    public void save(JsonObject out) {
        out.addProperty(name, value);
    }

    @Override
    public void load(JsonObject in) {
        if (in.has(name)) {
            try { set(in.get(name).getAsString()); } catch (Exception ignored) {}
        }
    }
}
