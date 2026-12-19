package dev.nimbus.module;

import dev.nimbus.gui.Draw;
import dev.nimbus.setting.ColorSetting;
import dev.nimbus.setting.NumberSetting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;

public final class PlayerRadar extends Module {
    private final NumberSetting range,size;
    private final ColorSetting color;
    public PlayerRadar(){
        super("Player Radar","North-up map of nearby loaded players.",Category.PLAYER);
        persistEnabled = false;
        range=add(new NumberSetting("Range",64,16,128,8," blocks"));
        size=add(new NumberSetting("Radar Size",96,64,132,4," px"));
        color=add(new ColorSetting("Marker Color",0x70DFC9));
    }
    public int render(GuiGraphics g,Minecraft mc,int bottom){
        if(!isActive(mc))return bottom;
        int side=Math.min(size.getInt(),Math.min(g.guiWidth()/3,bottom-HudPanel.minY(g)-14));
        if(side<44)return bottom;
        int x=8,y=bottom-side-14,cx=x+side/2,cy=y+14+side/2;
        g.nextStratum();Draw.round(g,x,y,side,side+14,8,Draw.BG,.92f);
        Draw.rect(g,cx,y+17,1,side-6,0xA3B7C8,.25f);
        Draw.rect(g,x+3,cy,side-6,1,0xA3B7C8,.25f);
        Draw.text(g,"RADAR  N",x+5,y+3,Draw.SUB,1);
        Draw.round(g,cx-2,cy-2,5,5,2,0xFFFFFF,1);
        var origin=mc.player.position();
        for(var p:mc.level.players()){
            if(p==mc.player||p.isInvisible()||p.isSpectator()||!p.isAlive())continue;
            var d=p.position().subtract(origin);
            if(d.x*d.x+d.z*d.z>range.get()*range.get())continue;
            int px=cx+(int)Math.round(d.x/range.get()*(side/2-5)),py=cy+(int)Math.round(d.z/range.get()*(side/2-5));
            Draw.round(g,px-2,py-2,5,5,2,color.getRGB(),1);
        }
        return y-5;
    }
}
