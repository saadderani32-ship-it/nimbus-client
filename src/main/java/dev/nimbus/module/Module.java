package dev.nimbus.module;

import java.util.ArrayList;
import java.util.List;

import dev.nimbus.setting.Setting;
import net.minecraft.client.Minecraft;

public abstract class Module {
    public final String name;
    public final String description;
    public final Category category;
    public final List<Setting> settings = new ArrayList<>();
    /** False for modules that are always active (the Interface module). */
    public boolean toggleable = true;
    protected boolean enabled;
    /** Session-only modules can save settings without restoring active state. */
    public boolean persistEnabled = true;

    private String currentGroup = "";

    protected Module(String name, String description, Category category) {
        this.name = name;
        this.description = description;
        this.category = category;
    }

    protected void group(String group) {
        this.currentGroup = group;
    }

    protected <T extends Setting> T add(T setting) {
        setting.group = currentGroup;
        settings.add(setting);
        return setting;
    }

    public String id() {
        return name.toLowerCase().replace(' ', '_');
    }

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean value) {
        if (!toggleable || value == enabled) {
            return;
        }
        enabled = value;
        if (value) {
            onEnable();
        } else {
            onDisable();
        }
    }

    public void toggle() {
        setEnabled(!enabled);
    }

    public void onEnable() {
    }

    public void onDisable() {
    }

    /** Called every client tick while the module is enabled. */
    public void onTick(Minecraft mc) {
    }
}

