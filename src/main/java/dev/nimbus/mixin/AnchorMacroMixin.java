package dev.nimbus.mixin;

import dev.nimbus.module.AnchorMacro;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(MultiPlayerGameMode.class)
public abstract class AnchorMacroMixin {
    @Inject(method = "useItemOn", at = @At("RETURN"), require = 0)
    private void nimbus$anchorMacro(LocalPlayer player, InteractionHand hand, BlockHitResult hit, CallbackInfoReturnable<InteractionResult> cir) {
        try {
            InteractionResult result = cir.getReturnValue();
            if (result == null) return;
            if (!result.consumesAction()) return;
            if (hand != InteractionHand.MAIN_HAND) return;
            Minecraft mc = Minecraft.getInstance();
            if (AnchorMacro.INSTANCE != null) {
                AnchorMacro.INSTANCE.onBlockUsed(mc, hit);
            }
        } catch (Throwable ignored) {
            // never break block interaction
        }
    }
}
