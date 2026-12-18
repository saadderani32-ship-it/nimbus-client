package dev.nimbus.render;

import dev.nimbus.gui.Draw;
import dev.nimbus.module.HudModule;
import dev.nimbus.module.Freecam;
import dev.nimbus.module.RegionMap;
import dev.nimbus.module.SusChunkFinder;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;

public final class HudRenderer {
    private HudRenderer() {}
    public static void init() {
        HudElementRegistry.attachElementAfter(VanillaHudElements.SUBTITLES,
            Identifier.fromNamespaceAndPath("nimbus", "overlay"), (g,ticks) -> {
                Minecraft mc=Minecraft.getInstance();
                if (mc.player==null || mc.level==null || mc.screen instanceof dev.nimbus.gui.ClickGuiScreen) return;
                float old=Draw.fade;
                Draw.fade=1;
                try {
                    if(SusChunkFinder.INSTANCE.isEnabled())SusChunkFinder.INSTANCE.renderLabels(g,mc);
                    g.nextStratum();
                    if (RegionMap.INSTANCE.isEnabled()) RegionMap.INSTANCE.renderHud(g,mc);
                    g.nextStratum();
                    if (HudModule.INSTANCE.isEnabled()) HudModule.INSTANCE.renderHud(g);
                    if (Freecam.active(mc)) {
                        g.nextStratum();
                        String msg = "FREECAM  |  Camera only";
                        int w = Draw.width(msg)+14, x=(g.guiWidth()-w)/2;
                        Draw.round(g,x,6,w,16,5,0x101722,.85f);
                        Draw.text(g,msg,x+7,10,0xE4F0FF,1);
                    }
                } finally { Draw.fade=old; }
            });
    }
}
