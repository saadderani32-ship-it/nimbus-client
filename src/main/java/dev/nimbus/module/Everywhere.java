package dev.nimbus.module;

import dev.nimbus.setting.BoolSetting;
import dev.nimbus.setting.NumberSetting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Abilities;
import net.minecraft.world.level.GameType;

/**
 * Switches the local player to spectator mode so the camera can travel anywhere,
 * then restores the original game mode when the module is turned off.
 * Only usable in a world this client hosts (singleplayer or its own LAN world).
 */
public final class Everywhere extends Module {
    public static Everywhere INSTANCE;

    public final NumberSetting flySpeed;
    public final BoolSetting notifications;

    private GameType originalMode;
    private float originalFlySpeed;
    private boolean applied;

    public Everywhere() {
        super("Everywhere", "Spectator camera for the local player in worlds you host (singleplayer/LAN). Restores your original game mode when off.", Category.CAMERA);
        INSTANCE = this;
        requireLocalWorld();

        group("Camera");
        flySpeed = add(new NumberSetting("Fly Speed", 1.0, 0.1, 10.0, 0.1, "x"));
        notifications = add(new BoolSetting("Notifications", true));
    }

    @Override
    public void onEnable() {
        Minecraft mc = Minecraft.getInstance();
        IntegratedServer server = mc.getSingleplayerServer();
        ServerPlayer self = server == null || mc.player == null
                ? null : server.getPlayerList().getPlayer(mc.player.getUUID());
        if (self == null) {
            originalMode = null;
            applied = false;
            if (mc.player != null) {
                mc.player.displayClientMessage(Component.literal("Everywhere: could not switch game mode"), true);
            }
            setEnabled(false);
            return;
        }

        originalMode = self.gameMode();
        originalFlySpeed = mc.player.getAbilities().getFlyingSpeed();
        self.setGameMode(GameType.SPECTATOR);
        applySpeed(mc);
        applied = true;
        if (notifications.get()) {
            mc.player.displayClientMessage(Component.literal("Everywhere: spectator camera ON"), true);
        }
    }

    @Override
    public void onDisable() {
        Minecraft mc = Minecraft.getInstance();
        if (applied && originalMode != null && mc.player != null) {
            IntegratedServer server = mc.getSingleplayerServer();
            ServerPlayer self = server == null ? null : server.getPlayerList().getPlayer(mc.player.getUUID());
            if (self != null) self.setGameMode(originalMode);
            Abilities abilities = mc.player.getAbilities();
            abilities.setFlyingSpeed(originalFlySpeed);
            if (notifications.get()) {
                mc.player.displayClientMessage(
                        Component.literal("Everywhere: restored " + originalMode.getSerializedName()), true);
            }
        }
        applied = false;
        originalMode = null;
    }

    @Override
    public void onTick(Minecraft mc) {
        if (!applied || mc.player == null) return;
        Abilities abilities = mc.player.getAbilities();
        float target = 0.05f * flySpeed.getF();
        if (Math.abs(abilities.getFlyingSpeed() - target) > 1.0e-4f) {
            applySpeed(mc);
        }
    }

    private void applySpeed(Minecraft mc) {
        if (mc.player == null) return;
        mc.player.getAbilities().setFlyingSpeed(0.05f * flySpeed.getF());
        mc.player.onUpdateAbilities();
    }
}
