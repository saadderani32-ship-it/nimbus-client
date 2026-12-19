package dev.nimbus.module;

import java.util.List;
import dev.nimbus.gui.Draw;
import net.minecraft.client.gui.GuiGraphics;

/** Small bottom-left text panels shared by compatible overlays. */
public final class HudPanel {
    private HudPanel(){}
    public static int minY(GuiGraphics g){
        var mc=net.minecraft.client.Minecraft.getInstance();
        if(RegionMap.INSTANCE!=null&&RegionMap.INSTANCE.isEnabled()&&mc.level!=null
                &&mc.level.dimension().equals(net.minecraft.world.level.Level.OVERWORLD)){
            int size=Math.min(RegionMap.INSTANCE.mapSize.getInt(),Math.max(72,Math.min(g.guiWidth()/2-20,g.guiHeight()-58)));
            return size/9*9+56;
        }
        return 8;
    }
    public static int draw(GuiGraphics g,int bottom,String title,List<String> rows,int color){
        if(rows.isEmpty())return bottom;
        int w=Draw.width(title)+16;
        for(String line:rows)w=Math.max(w,Draw.width(line)+16);
        w=Math.min(w,Math.max(48,g.guiWidth()/2-12));
        int h=19+rows.size()*11;
        int y=bottom-h;
        if(y<minY(g))return bottom;
        g.nextStratum();
        Draw.round(g,8,y,w,h,8,Draw.BG,.90f);
        g.nextStratum();
        Draw.text(g,Draw.clip(title,w-12),14,y+5,color,1);
        for(int i=0;i<rows.size();i++) Draw.text(g,Draw.clip(rows.get(i),w-12),14,y+17+i*11,Draw.TEXT,1);
        return y-5;
    }
}
