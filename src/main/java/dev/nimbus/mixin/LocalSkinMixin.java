package dev.nimbus.mixin;

import dev.nimbus.module.SkinChanger;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.world.entity.player.PlayerSkin;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(AbstractClientPlayer.class)
public abstract class LocalSkinMixin {
    @Inject(method="getSkin",at=@At("RETURN"),cancellable=true)
    private void nimbus$localSkin(CallbackInfoReturnable<PlayerSkin> cir){
        if((Object)this==Minecraft.getInstance().player&&SkinChanger.INSTANCE!=null)
            cir.setReturnValue(SkinChanger.INSTANCE.override(cir.getReturnValue()));
    }
}
