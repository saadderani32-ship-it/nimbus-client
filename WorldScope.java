package dev.nimbus.module;

import net.minecraft.client.Minecraft;

/** World-inspection features run only when this Minecraft instance hosts the world. */
public final class WorldScope {
    private WorldScope() {}
    public static boolean local(Minecraft mc) {
        return mc != null && mc.level != null && mc.player != null
                && mc.player.isAlive() && mc.getSingleplayerServer()!=null;
    }
}
