package dev.nimbus.setting;

import java.util.function.BooleanSupplier;

import com.google.gson.JsonObject;

/** Base class for every configurable value shown in the ClickGUI. */
public abstract class Setting {
    public final String name;
    public String group = "";
    private BooleanSupplier visible = () -> true;

    protected Setting(String name) {
        this.name = name;
    }

    /** Hide this setting in the GUI unless the condition holds. */
    public void visibleWhen(BooleanSupplier condition) {
        this.visible = condition;
    }

    public boolean isVisible() {
        return visible.getAsBoolean();
    }

    public abstract void save(JsonObject out);

    public abstract void load(JsonObject in);
}

