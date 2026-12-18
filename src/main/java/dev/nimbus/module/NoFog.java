package dev.nimbus.module;
public final class NoFog extends Module {
    public static NoFog INSTANCE;
    public NoFog(){
        super("No Fog","Disable visual fog in any world.",Category.CAMERA);
        INSTANCE=this;
    }
}
