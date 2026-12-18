package dev.nimbus.setting;

import com.google.gson.JsonObject;

public class ModeSetting extends Setting {
    public final String[] modes;
    private int index;

    public ModeSetting(String name, String def, String... modes) {
        super(name);
        this.modes = modes;
        for (int i = 0; i < modes.length; i++) {
            if (modes[i].equals(def)) {
                index = i;
            }
        }
    }

    public String getMode() {
        return modes[index];
    }

    public int getIndex() {
        return index;
    }

    public void setIndex(int i) {
        this.index = Math.floorMod(i, modes.length);
    }

    public void next() {
        setIndex(index + 1);
    }

    public void prev() {
        setIndex(index - 1);
    }

    public boolean is(String mode) {
        return modes[index].equals(mode);
    }

    @Override
    public void save(JsonObject out) {
        out.addProperty(name, modes[index]);
    }

    @Override
    public void load(JsonObject in) {
        if (in.has(name)) {
            try {
                String v = in.get(name).getAsString();
                for (int i = 0; i < modes.length; i++) {
                    if (modes[i].equals(v)) {
                        index = i;
                    }
                }
            } catch (Exception ignored) {
            }
        }
    }
}

