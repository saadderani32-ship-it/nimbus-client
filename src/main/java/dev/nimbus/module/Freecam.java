package dev.nimbus.module;

import dev.nimbus.setting.NumberSetting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.phys.Vec3;

/**
 * Detached camera that works in single-player and on servers. Only the rendered viewpoint moves;
 * the actual player's position, velocity, abilities, and gravity are untouched.
 */
public final class Freecam extends Module {
    public static Freecam INSTANCE;
    public final NumberSetting speed;
    private ClientLevel world;
    private LocalPlayer player;
    private Vec3 previous, position;
    private float yaw,pitch;

    public Freecam() {
        super("Freecam", "Independent camera that detaches your view from your player. Works in any world or server.", Category.CAMERA);
        INSTANCE = this;
        persistEnabled = false; // never auto-start after a restart
        group("Camera");
        speed = add(new NumberSetting("Flight Speed", 12, 1, 40, 1, " blocks/s"));
    }

    private static boolean permitted(Minecraft mc) {
        return mc != null && mc.level != null && mc.player != null && mc.player.isAlive();
    }

    @Override public void setEnabled(boolean value) {
        if (value && !permitted(Minecraft.getInstance())) {
            var p = Minecraft.getInstance().player;
            if (p != null) p.displayClientMessage(Component.literal("Freecam: join a world first"), true);
            return;
        }
        super.setEnabled(value);
    }

    @Override public void onEnable() {
        var mc = Minecraft.getInstance();
        world = mc.level;
        player = mc.player;
        previous = position = player.getEyePosition();
        yaw=player.getYRot(); pitch=player.getXRot();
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
        var delta = FreecamMotion.step(f.yaw, forward, side, up, f.speed.get(), keys.sprint());
        f.position = f.position.add(delta.x(),delta.y(),delta.z());
    }

    public void turnCamera(double dx,double dy) {
        var rotation=FreecamMotion.turn(yaw,pitch,dx,dy);
        yaw=rotation.yaw();pitch=rotation.pitch();
    }

    public float cameraYaw(){return yaw;}
    public float cameraPitch(){return pitch;}

    public Vec3 cameraPosition(float partialTick) {
        return previous.lerp(position, Math.max(0, Math.min(1, partialTick)));
    }

    @Override public void onTick(Minecraft mc) {
        if (!active(mc)) setEnabled(false);
    }
}
