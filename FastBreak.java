package dev.nimbus.module;
import net.minecraft.client.Minecraft;
public final class FastBreak extends Module {
    public static FastBreak INSTANCE;
    public FastBreak(){
        super("Fast Break","Remove the creative block-break delay.",Category.CAMERA);
        INSTANCE=this;
        persistEnabled = false;
    }
    public static boolean allowed(Minecraft mc){
        return INSTANCE!=null&&INSTANCE.isActive(mc)&&mc.player!=null&&mc.player.getAbilities().instabuild&&!Freecam.active(mc);
    }
}
