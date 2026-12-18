package dev.nimbus.module;

import java.util.List;

import dev.nimbus.setting.BoolSetting;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;

/** Highlights monster spawners and trial spawners, with optional chat alerts. */
public class SpawnerFinder extends FinderModule {
    public BoolSetting chatAlerts;
    public BoolSetting showCoords;

    @Override public String displayName() { return "Spawner ESP"; }
    public SpawnerFinder() {
        super("Spawner Finder",
                "Highlights spawners and trial spawners.",
                TargetType.SPAWNER,
                TargetType.TRIAL_SPAWNER);

        group("Alerts");
        chatAlerts = add(new BoolSetting("Chat Alerts", true));
        showCoords = add(new BoolSetting("Show Coordinates", true));
        showCoords.visibleWhen(() -> chatAlerts.get());
    }

    @Override
    protected void onNewTargets(Minecraft mc, List<Target> fresh) {
        if (!chatAlerts.get() || mc.player == null) {
            return;
        }
        if (fresh.size() > 3) {
            send(mc, "Found " + fresh.size() + " new spawners nearby.");
            return;
        }
        for (Target t : fresh) {
            BlockPos p = t.pos();
            String where = showCoords.get() ? " at " + p.getX() + ", " + p.getY() + ", " + p.getZ() : "";
            send(mc, t.type().label.replaceAll("s$", "") + " found" + where);
        }
    }

    private static void send(Minecraft mc, String text) {
        mc.player.displayClientMessage(
                Component.literal("[Nimbus] " + text).withStyle(ChatFormatting.GREEN), false);
    }
}

