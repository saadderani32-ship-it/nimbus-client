package dev.nimbus.module;

import dev.nimbus.setting.NumberSetting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.phys.Vec3;

/**
 * Private single-player inspection camera. Only the rendered viewpoint moves;
 * the actual player's position, velocity, abilities, and gravity are untouched.
 */
public final class Freecam extends Module {
    public static Freecam INSTANCE;
    public final NumberSetting speed;
    private ClientLevel world;
    private LocalPlayer player;
    private Vec3 previous, position;

    public Freecam() {
        super("Freecam", "Independent camera in private single-player worlds.", Category.CLIENT);
        INSTANCE = this;
        persistEnabled = false;
        group("Camera");
        speed = add(new NumberSetting("Flight Speed", 12, 1, 40, 1, " blocks/s"));
    }

    private static boolean permitted(Minecraft mc) {
        return mc.player != null && mc.level != null && mc.getSingleplayerServer() != null
                && !mc.getSingleplayerServer().isPublished()
                && mc.player.isAlive();
    }

    @Override public void setEnabled(boolean value) {
        if (value && !permitted(Minecraft.getInstance())) {
            var p = Minecraft.getInstance().player;
            if (p != null) p.displayClientMessage(Component.literal("Freecam: private single-player only"), true);
            return;
        }
        super.setEnabled(value);
    }

    @Override public void onEnable() {
        var mc = Minecraft.getInstance();
        world = mc.level;
        player = mc.player;
        previous = position = player.getEyePosition();
    }

    @Override public void onDisable() {
        previous = position = null;
        world = null;
        player = null;
    }

    public static boolean active(Minecraft mc) {
        Freecam f = INSTANCE;
        return f != null && f.isEnabled() && permitted(mc)
                && f.world == mc.level && f.player == mc.player && f.position != null;
    }

    /** Intercept movement only; no modification of player velocity or flying abilities. */
    public static void capture(Input keys, Minecraft mc) {
        if (!active(mc)) return;
        Freecam f = INSTANCE;
        f.previous = f.position;
        if (mc.screen != null || mc.isPaused()) return;
        double forward = (keys.forward() ? 1 : 0) - (keys.backward() ? 1 : 0);
        double side = (keys.left() ? 1 : 0) - (keys.right() ? 1 : 0);
        double up = (keys.jump() ? 1 : 0) - (keys.shift() ? 1 : 0);
        var delta = FreecamMotion.step(mc.player.getYRot(), forward, side, up, f.speed.get(), keys.sprint());
        f.position = f.position.add(delta.x(),delta.y(),delta.z());
    }

    public Vec3 cameraPosition(float partialTick) {
        return previous.lerp(position, Math.max(0, Math.min(1, partialTick)));
    }

    @Override public void onTick(Minecraft mc) {
        if (!active(mc)) setEnabled(false);
    }
}
