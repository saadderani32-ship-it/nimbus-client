package dev.nimbus.mixin;

import dev.nimbus.module.Freecam;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Uses vanilla spectator terrain visibility for the detached local-host camera. */
@Mixin(LevelRenderer.class)
public abstract class FreecamTerrainMixin {
    @ModifyVariable(method="cullTerrain",at=@At("HEAD"),argsOnly=true,ordinal=0,require=0)
    private boolean nimbus$cameraTerrain(boolean spectator) {
        return spectator || Freecam.active(Minecraft.getInstance());
    }
}
