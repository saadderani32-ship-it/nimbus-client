package dev.nimbus.module;

import java.util.Comparator;
import java.util.List;
import dev.nimbus.setting.*;
import dev.nimbus.gui.Draw;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;

public final class HudModule extends Module {
    public static HudModule INSTANCE;
    public final BoolSetting logo, modules, rainbow, background, showSelf;
    public final ColorSetting logoColor, listColor;
    public final NumberSetting logoSize, listScale, opacity;
    public HudModule() {
        super("HUD", "Nimbus logo and active module list.", Category.CLIENT);
        INSTANCE = this;
        group("Logo");
        logo = add(new BoolSetting("Show Nimbus", true));
        logoColor = add(new ColorSetting("Logo Color", 0xFFFFFF));
        rainbow = add(new BoolSetting("Rainbow Logo", false));
        logoSize = add(new NumberSetting("Logo Size", 2.5, 1, 4, .1, "x"));
        group("Module List");
        modules = add(new BoolSetting("Show Modules", true));
        listColor = add(new ColorSetting("Module Color", 0xFFFFFF));
        listScale = add(new NumberSetting("List Size", 1, .7, 1.5, .1, "x"));
        showSelf = add(new BoolSetting("Include HUD", true));
        background = add(new BoolSetting("List Background", true));
        opacity = add(new NumberSetting("Background Opacity", 55, 0, 100, 1, "%"));
    }

    public void renderHud(GuiGraphics g) {
        int right = g.guiWidth() - 8;
        int y = 8;
        if (logo.get()) {
            float scale = Math.min(logoSize.getF(), g.guiWidth() / 110f);
            int rgb = rainbow.get() ? Mth.hsvToRgb((System.currentTimeMillis() % 6000L) / 6000f, .7f, 1f) : logoColor.getRGB();
            g.pose().pushMatrix();
            g.pose().translate(right - (Draw.width("Nimbus") + 2) * scale, y);
            g.pose().scale(scale);
            Draw.bold(g, "Nimbus", 0, 0, rgb, 1);
            g.pose().popMatrix();
            y += Math.round(12 * scale) + 3;
        }
        if (!modules.get()) return;
        float scale = listScale.getF();
        List<Module> active = ModuleManager.all().stream()
                .filter(m -> m.toggleable && m.isEnabled() && (m != this || showSelf.get()))
                .sorted(Comparator.comparingInt((Module m) -> Draw.width(m.name)).reversed())
                .toList();
        for (Module m : active) {
            int w = Draw.width(m.name) + 12;
            g.pose().pushMatrix();
            g.pose().translate(right - w * scale, y);
            g.pose().scale(scale);
            if (background.get()) Draw.round(g, 0, 0, w, 13, 2, 0x111817, opacity.getF()/100);
            Draw.rect(g, w - 2, 1, 2, 11, listColor.getRGB(), 1);
            Draw.text(g, m.name, 4, 3, listColor.getRGB(), 1);
            g.pose().popMatrix();
            y += Math.round(14 * scale);
        }
    }
}
