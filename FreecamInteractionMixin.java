package dev.nimbus.mixin;

import dev.nimbus.module.Freecam;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** An inspection camera never acts as a remote mining or interaction tool. */
@Mixin(Minecraft.class)
public abstract class FreecamInteractionMixin {
    @Inject(method = "startAttack", at = @At("HEAD"), cancellable = true)
    private void nimbus$preventAttack(CallbackInfoReturnable<Boolean> cir) {
        if (Freecam.active((Minecraft)(Object)this)) cir.setReturnValue(false);
    }
    @Inject(method = "continueAttack", at = @At("HEAD"), cancellable = true)
    private void nimbus$preventMining(boolean breaking, CallbackInfo ci) {
        Minecraft mc = (Minecraft)(Object)this;
        if (Freecam.active(mc) && breaking) {
            if (mc.gameMode != null) mc.gameMode.stopDestroyBlock();
            ci.cancel();
        }
    }
    @Inject(method = "startUseItem", at = @At("HEAD"), cancellable = true)
    private void nimbus$preventUse(CallbackInfo ci) {
        if (Freecam.active((Minecraft)(Object)this)) ci.cancel();
    }
}
