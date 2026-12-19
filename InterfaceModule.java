package dev.nimbus.module;

import dev.nimbus.setting.BoolSetting;
import dev.nimbus.setting.ColorSetting;
import dev.nimbus.setting.NumberSetting;
import net.minecraft.util.Mth;

/** Always-on module that owns the look of the ClickGUI. */
public class InterfaceModule extends Module {
    public static InterfaceModule INSTANCE;

    public ColorSetting accent;
    public BoolSetting rainbow;
    public BoolSetting blur;
    public NumberSetting radius;
    public NumberSetting opacity;
    public NumberSetting animSpeed;

    public InterfaceModule() {
        super("Interface", "Colors and appearance of the menu.", Category.SETTINGS);
        INSTANCE = this;
        toggleable = false;
        enabled = true;

        group("Theme");
        accent = add(new ColorSetting("Accent Color", 0xB48CFF));
        rainbow = add(new BoolSetting("Rainbow Accent", false));
        radius = add(new NumberSetting("Corner Radius", 12, 2, 16, 1, " px"));
        opacity = add(new NumberSetting("Panel Opacity", 96, 40, 100, 1, "%"));
        blur = add(new BoolSetting("Blur Background",true));
        group("Motion");
        animSpeed = add(new NumberSetting("Animation Speed", 1.0, 0.5, 2.0, 0.1, "x"));
    }

    @Override public String displayName() { return "Settings"; }

    private float hue() {
        if (rainbow.get()) {
            return (System.currentTimeMillis() % 8000L) / 8000f;
        }
        return accent.h;
    }

    public int accentRgb() {
        if (rainbow.get()) {
            return Mth.hsvToRgb(hue(), 0.55f, 1f) & 0xFFFFFF;
        }
        return accent.getRGB();
    }

    public int accent2Rgb() {
        float s = rainbow.get() ? 0.55f : accent.s;
        float v = rainbow.get() ? 1f : accent.v;
        return Mth.hsvToRgb((hue() + 0.12f) % 1f, s, v) & 0xFFFFFF;
    }
}

