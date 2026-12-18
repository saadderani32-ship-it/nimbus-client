package dev.nimbus.mixin;

import dev.nimbus.module.Freecam;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Camera.class)
public abstract class FreecamCameraMixin {
    @Shadow protected abstract void setPosition(Vec3 pos);
    @Shadow protected abstract void setRotation(float yaw, float pitch);
    @Shadow private boolean detached;

    @Inject(method = "setup", at = @At("RETURN"))
    private void nimbus$inspectionCamera(Level level, Entity entity, boolean thirdPerson,
            boolean inverse, float partialTick, CallbackInfo ci) {
        Minecraft mc = Minecraft.getInstance();
        if (!Freecam.active(mc) || entity != mc.player) return;
        setPosition(Freecam.INSTANCE.cameraPosition(partialTick));
        setRotation(Freecam.INSTANCE.cameraYaw(), Freecam.INSTANCE.cameraPitch());
        detached = true;
    }
}
