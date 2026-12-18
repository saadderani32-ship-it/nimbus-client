package dev.nimbus.module;
import java.util.List;
import dev.nimbus.setting.ColorSetting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
public final class DirectionHud extends Module {
    private final ColorSetting color;
    public DirectionHud(){
        super("Direction Indicators","Compass heading and camera orientation.",Category.PLAYER);
        color=add(new ColorSetting("Color",0x98E8D1));
    }
    public static String cardinal(double yaw){
        String[] labels={"S","SW","W","NW","N","NE","E","SE"};
        return labels[Math.floorMod((int)Math.round(yaw/45.0),8)];
    }
    public int render(GuiGraphics g,Minecraft mc,int bottom){
        float yaw=mc.gameRenderer.getMainCamera().yRot(), pitch=mc.gameRenderer.getMainCamera().xRot();
        return HudPanel.draw(g,bottom,"COMPASS",List.of(cardinal(yaw)+"  |  yaw "+Math.round(yaw)+"°","Pitch "+Math.round(pitch)+"°"),color.getRGB());
    }
}
