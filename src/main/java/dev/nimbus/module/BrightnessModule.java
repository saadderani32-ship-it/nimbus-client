package dev.nimbus.module;
import net.minecraft.client.Minecraft;

/** Maximum vanilla brightness; restores the original value on disable. */
public final class BrightnessModule extends Module {
    private Double original;
    public BrightnessModule(){
        super("Fullbright","Set vanilla brightness to maximum; does not change world light.",Category.RENDER);
        requireLocalWorld();
    }
    @Override public void onTick(Minecraft mc){
        if(original==null)original=mc.options.gamma().get();
        if(mc.options.gamma().get()<1.0)mc.options.gamma().set(1.0);
    }
    @Override public void onDisable(){
        if(original!=null){var mc=Minecraft.getInstance();mc.options.gamma().set(original);mc.options.save();original=null;}
    }
}
