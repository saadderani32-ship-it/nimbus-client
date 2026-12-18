package dev.nimbus.module;
public final class NoFog extends Module {
    public static NoFog INSTANCE;
    public NoFog(){
        super("No Fog","Disable visual fog in locally hosted worlds.",Category.CAMERA);
        INSTANCE=this;requireLocalWorld();
    }
}
