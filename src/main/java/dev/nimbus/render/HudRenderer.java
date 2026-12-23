package dev.nimbus.render;

import dev.nimbus.gui.Draw;
import dev.nimbus.module.*;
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
                    if(SusChunkFinder.INSTANCE.isActive(mc))SusChunkFinder.INSTANCE.renderLabels(g,mc);
                    for(var module:ModuleManager.all())if(module instanceof EntityVisuals e)e.renderLabels(g,mc);
                    g.nextStratum();
                    if (RegionMap.INSTANCE.isEnabled()) RegionMap.INSTANCE.renderHud(g,mc);
                    g.nextStratum();
                    if (HudModule.INSTANCE.isEnabled()) HudModule.INSTANCE.renderHud(g);
                    int bottom=g.guiHeight()-45;
                    for(var module:ModuleManager.all()){
                        if(!module.isActive(mc))continue;
                        if(module instanceof CoordinateHud c)bottom=c.render(g,mc,bottom);
                        else if(module instanceof DirectionHud d)bottom=d.render(g,mc,bottom);
                        else if(module instanceof EquipmentHud e)bottom=e.render(g,mc,bottom);
                        else if(module instanceof Waypoints w)bottom=w.render(g,mc,bottom);
                        else if(module instanceof PlayerRadar r)bottom=r.render(g,mc,bottom);
                        else if(module instanceof FakeStats f)bottom=f.render(g,mc,bottom);
                    }
                    if (Freecam.active(mc)) {
                        g.nextStratum();
                        String msg = "FREECAM  |  Camera only";
                        int w = Draw.width(msg)+14, x=(g.guiWidth()-w)/2;
                        Draw.round(g,x,6,w,16,8,Draw.BG,.92f);
                        Draw.text(g,msg,x+7,10,Draw.TEXT,1);
                    }
                } finally { Draw.fade=old; }
            });
    }
}
