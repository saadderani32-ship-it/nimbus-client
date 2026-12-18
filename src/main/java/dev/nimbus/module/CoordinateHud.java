package dev.nimbus.module;
import java.util.List;
import dev.nimbus.setting.ColorSetting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
public final class CoordinateHud extends Module {
    private final ColorSetting color;
    public CoordinateHud(){
        super("Coordinate HUD","Show your current XYZ position and dimension.",Category.BASE);
        color=add(new ColorSetting("Color",0x9EC9FF));
    }
    public int render(GuiGraphics g,Minecraft mc,int bottom){
        var p=mc.player.blockPosition();
        return HudPanel.draw(g,bottom,"POSITION",List.of(p.getX()+"  "+p.getY()+"  "+p.getZ(),
            mc.level.dimension().identifier().toString()),color.getRGB());
    }
}
