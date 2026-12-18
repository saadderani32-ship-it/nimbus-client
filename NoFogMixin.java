package dev.nimbus.mixin;
import dev.nimbus.module.NoFog;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.fog.FogRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
@Mixin(FogRenderer.class)
public abstract class NoFogMixin {
    @ModifyVariable(method="getBuffer",at=@At("HEAD"),argsOnly=true,ordinal=0,require=0)
    private FogRenderer.FogMode nimbus$fog(FogRenderer.FogMode mode){
        return NoFog.INSTANCE!=null&&NoFog.INSTANCE.isActive(Minecraft.getInstance())?FogRenderer.FogMode.NONE:mode;
    }
}
