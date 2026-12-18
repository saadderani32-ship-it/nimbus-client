package dev.nimbus.render;

import dev.nimbus.gui.Draw;
import dev.nimbus.module.HudModule;
import dev.nimbus.module.RegionMap;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;

public final class HudRenderer {
    private HudRenderer() {}
    public static void init() {
        HudElementRegistry.attachElementBefore(VanillaHudElements.CHAT,
            Identifier.fromNamespaceAndPath("nimbus", "overlay"), (g,ticks) -> {
                Minecraft mc=Minecraft.getInstance();
                if (mc.player==null || mc.level==null || mc.screen!=null) return;
                float old=Draw.fade;
                Draw.fade=1;
                try {
                    if (RegionMap.INSTANCE.isEnabled()) RegionMap.INSTANCE.renderHud(g,mc);
                    if (HudModule.INSTANCE.isEnabled()) HudModule.INSTANCE.renderHud(g);
                } finally { Draw.fade=old; }
            });
    }
}
