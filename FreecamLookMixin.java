package dev.nimbus.mixin;

import dev.nimbus.module.Freecam;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Mouse look rotates the detached camera instead of turning the local physical player. */
@Mixin(Entity.class)
public abstract class FreecamLookMixin {
    @Inject(method="turn",at=@At("HEAD"),cancellable=true,require=0)
    private void nimbus$freeLook(double dx,double dy,CallbackInfo ci){
        Minecraft mc=Minecraft.getInstance();
        if(mc==null||(Object)this!=mc.player||!Freecam.active(mc))return;
        Freecam.INSTANCE.turnCamera(dx,dy);ci.cancel();
    }
}
