package dev.nimbus.module;
import dev.nimbus.setting.NumberSetting;
import net.minecraft.client.Minecraft;
public final class CustomCamera extends Module {
    private final NumberSetting fov;
    private Integer original;
    public CustomCamera(){
        super("Custom Camera","Adjust the camera's field of view.",Category.CAMERA);
        fov=add(new NumberSetting("Field of View",90,30,110,1,"°"));
        persistEnabled=false;
    }
    @Override public void onTick(Minecraft mc){
        if(original==null)original=mc.options.fov().get();
        if(mc.options.fov().get()!=fov.getInt())mc.options.fov().set(fov.getInt());
    }
    @Override public void onDisable(){
        if(original!=null){var mc=Minecraft.getInstance();mc.options.fov().set(original);mc.options.save();original=null;}
    }
}
