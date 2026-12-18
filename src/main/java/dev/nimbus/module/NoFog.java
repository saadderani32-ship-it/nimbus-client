package dev.nimbus.module;
public final class NoFog extends Module {
    public static NoFog INSTANCE;
    public NoFog(){
        super("No Fog","Disable visual fog.",Category.CAMERA);
        INSTANCE=this;
        persistEnabled = false;
    }
}
