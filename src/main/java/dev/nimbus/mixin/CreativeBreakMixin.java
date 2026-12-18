package dev.nimbus.mixin;
import dev.nimbus.module.FastBreak;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
@Mixin(MultiPlayerGameMode.class)
public abstract class CreativeBreakMixin {
    @Shadow private int destroyDelay;
    @Inject(method="continueDestroyBlock",at=@At("HEAD"),require=0)
    private void nimbus$creativeDelay(BlockPos pos,Direction side,CallbackInfoReturnable<Boolean> cir){
        if(FastBreak.allowed(Minecraft.getInstance()))destroyDelay=0;
    }
}
