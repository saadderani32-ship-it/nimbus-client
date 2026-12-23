package dev.nimbus.module;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import dev.nimbus.setting.BoolSetting;
import dev.nimbus.setting.ModeSetting;
import dev.nimbus.setting.NumberSetting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Auto /rtp, then mines straight down. If it detects enough storage (chests etc) nearby,
 * disconnects and shows a "YOU FOUND A BASE!" message.
 */
public final class RtpBaseFinder extends Module {
    public static RtpBaseFinder INSTANCE;

    public final ModeSetting rtpCommand;
    public final NumberSetting minChests;
    public final NumberSetting detectRadius;
    public final NumberSetting yTarget;
    public final NumberSetting delayTicks;
    public final NumberSetting rtpCooldown;
    public final BoolSetting autoRtp;
    public final BoolSetting autoMineDown;
    public final BoolSetting disconnectOnFind;
    public final BoolSetting chatNotify;

    private enum State { IDLE, RTP_SENT, WAIT_LAND, MINING_DOWN, FOUND }
    private State state = State.IDLE;
    private int ticks = 0;
    private int cooldown = 0;
    private Vec3 lastPos = null;
    private int stillTicks = 0;
    private boolean foundSent = false;

    public RtpBaseFinder() {
        super("RTP Base Finder", "Does /rtp, digs down, and leaves when it detects a base (storage count).", Category.BASE);
        INSTANCE = this;
        persistEnabled = false;

        group("RTP / Mining");
        autoRtp = add(new BoolSetting("Auto /rtp", true));
        rtpCommand = add(new ModeSetting("RTP Command", "/rtp", "/rtp", "/rtp overworld", "/wild", "/tpr"));
        autoMineDown = add(new BoolSetting("Auto Dig Down", true));
        yTarget = add(new NumberSetting("Dig Down To Y", -20, -64, 80, 1, ""));
        delayTicks = add(new NumberSetting("Action Delay", 5, 0, 40, 1, " ticks"));
        rtpCooldown = add(new NumberSetting("RTP Cooldown", 200, 20, 1200, 10, " ticks"));

        group("Base Detection");
        minChests = add(new NumberSetting("Min Storage To Leave", 6, 1, 100, 1, ""));
        detectRadius = add(new NumberSetting("Detect Radius", 48, 8, 128, 4, " blocks"));
        disconnectOnFind = add(new BoolSetting("Auto Disconnect", true));
        chatNotify = add(new BoolSetting("Chat Notify", true));
    }

    @Override
    public void onEnable() {
        state = State.IDLE;
        ticks = 0;
        cooldown = 0;
        lastPos = null;
        stillTicks = 0;
        foundSent = false;
    }

    @Override
    public void onDisable() {
        stopMining();
        state = State.IDLE;
    }

    private static void stopMining() {
        Minecraft mc = Minecraft.getInstance();
        try {
            mc.options.keyAttack.setDown(false);
            mc.options.keyDown.setDown(false);
            mc.options.keyJump.setDown(false);
        } catch (Throwable ignored) {}
    }

    private static void startMiningDown() {
        Minecraft mc = Minecraft.getInstance();
        try {
            mc.options.keyAttack.setDown(true);
            // look down
            if (mc.player != null) mc.player.setXRot(90f);
        } catch (Throwable ignored) {}
    }

    private void sendCmd(Minecraft mc, String cmd) {
        if (mc.getConnection() == null) return;
        String c = cmd.startsWith("/") ? cmd.substring(1) : cmd;
        try {
            mc.getConnection().sendCommand(c);
        } catch (Throwable t) {
            // If command send fails on this mapping, show message; user can type manually.
            if (mc.player != null) mc.player.displayClientMessage(Component.literal("[Nimbus] RTP command failed: " + cmd), false);
        }
    }

    private int countNearbyStorage(Minecraft mc) {
        ClientLevel level = mc.level;
        if (level == null || mc.player == null) return 0;
        Vec3 p = mc.player.position();
        int rBlocks = detectRadius.getInt();
        double rSq = (double) rBlocks * rBlocks;
        int pcx = Mth.floor(p.x) >> 4;
        int pcz = Mth.floor(p.z) >> 4;
        int chunkR = (rBlocks >> 4) + 1;
        int minY = Math.max(level.dimensionType().minY(), Mth.floor(p.y) - rBlocks);
        int maxY = Math.min((level.dimensionType().minY() + level.dimensionType().height()) - 1, Mth.floor(p.y) + rBlocks);

        int count = 0;
        Set<Long> counted = new HashSet<>();
        for (int cx = pcx - chunkR; cx <= pcx + chunkR; cx++) {
            for (int cz = pcz - chunkR; cz <= pcz + chunkR; cz++) {
                LevelChunk chunk = level.getChunkSource().getChunkNow(cx, cz);
                if (chunk == null) continue;
                LevelChunkSection[] sections = chunk.getSections();
                for (int si = 0; si < sections.length; si++) {
                    int baseY = level.getSectionYFromSectionIndex(si) * 16;
                    int top = baseY + 15;
                    if (top < minY || baseY > maxY) continue;
                    LevelChunkSection section = sections[si];
                    if (section.hasOnlyAir() || !section.maybeHas(TargetType::isStorageBlock)) continue;
                    for (int y = 0; y < 16; y++) {
                        int wy = baseY + y;
                        if (wy < minY || wy > maxY) continue;
                        for (int z = 0; z < 16; z++) {
                            for (int x = 0; x < 16; x++) {
                                BlockState st = section.getBlockState(x, y, z);
                                if (!TargetType.isStorageBlock(st)) continue;
                                int wx = cx * 16 + x;
                                int wz = cz * 16 + z;
                                double dx = wx + 0.5 - p.x;
                                double dy = wy + 0.5 - p.y;
                                double dz = wz + 0.5 - p.z;
                                if (dx*dx + dy*dy + dz*dz > rSq) continue;
                                BlockPos pos = new BlockPos(wx, wy, wz);
                                if (counted.add(pos.asLong())) {
                                    count++;
                                    if (count >= minChests.getInt()) return count;
                                }
                            }
                        }
                    }
                }
            }
        }
        return count;
    }

    private void handleFound(Minecraft mc, int count) {
        stopMining();
        state = State.FOUND;
        if (!foundSent) {
            foundSent = true;
            String msg = "YOU FOUND A BASE! (" + count + " storage blocks nearby)";
            if (chatNotify.get() && mc.player != null) {
                mc.player.displayClientMessage(Component.literal(msg), false);
            }
            // also overlay title-style message in action bar
            if (mc.player != null) {
                mc.player.displayClientMessage(Component.literal(msg), true);
            }
            if (disconnectOnFind.get()) {
                try {
                    if (mc.getConnection() != null) {
                        mc.getConnection().getConnection().disconnect(Component.literal(msg));
                    }
                } catch (Throwable t) {
                    // fallback: just stop
                }
            } else {
                setEnabled(false);
            }
        }
    }

    @Override
    public void onTick(Minecraft mc) {
        if (mc.player == null || mc.level == null || mc.getConnection() == null) {
            stopMining();
            return;
        }

        // base detection always active while enabled
        int storage = countNearbyStorage(mc);
        if (storage >= minChests.getInt()) {
            handleFound(mc, storage);
            return;
        }

        if (state == State.FOUND) return;

        if (cooldown > 0) cooldown--;
        if (ticks > 0) { ticks--; return; }

        switch (state) {
            case IDLE -> {
                if (autoRtp.get() && cooldown <= 0) {
                    sendCmd(mc, rtpCommand.getMode());
                    state = State.RTP_SENT;
                    ticks = delayTicks.getInt() + 10;
                    lastPos = mc.player.position();
                    stillTicks = 0;
                } else if (autoMineDown.get()) {
                    state = State.MINING_DOWN;
                }
            }
            case RTP_SENT -> {
                state = State.WAIT_LAND;
                ticks = 10;
                lastPos = mc.player.position();
                stillTicks = 0;
            }
            case WAIT_LAND -> {
                Vec3 now = mc.player.position();
                double moved = lastPos == null ? 999 : now.distanceToSqr(lastPos);
                lastPos = now;
                // consider landed when movement settles for a bit
                if (moved < 0.01 && mc.player.onGround()) {
                    stillTicks++;
                } else {
                    stillTicks = 0;
                }
                if (stillTicks >= 10) {
                    if (autoMineDown.get()) {
                        state = State.MINING_DOWN;
                        ticks = delayTicks.getInt();
                    } else {
                        // no mining; wait cooldown then rtp again
                        state = State.IDLE;
                        cooldown = rtpCooldown.getInt();
                    }
                } else {
                    ticks = 5;
                }
            }
            case MINING_DOWN -> {
                // keep looking down and mining
                startMiningDown();
                // if player is falling/free, just wait
                if (mc.player.getY() <= yTarget.get()) {
                    stopMining();
                    // finished digging down here, do another RTP cycle
                    state = State.IDLE;
                    cooldown = rtpCooldown.getInt();
                    ticks = delayTicks.getInt();
                } else {
                    // if under water/lava or no block below in reach, try to keep mining
                    try { mc.options.keyJump.setDown(mc.player.isInWater() || mc.player.isInLava()); } catch (Throwable ignored) {}
                    ticks = 2;
                }
            }
            default -> {}
        }
    }
}
