package dev.nimbus.module;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Set;

import org.joml.Matrix4fc;

import dev.nimbus.render.Batch;
import dev.nimbus.setting.BoolSetting;
import dev.nimbus.setting.ColorSetting;
import dev.nimbus.setting.ModeSetting;
import dev.nimbus.setting.NumberSetting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Finds storage blocks buried in the deepslate layer of loaded chunks and
 * reports their exact coordinates. Only loaded chunks are inspected; nothing
 * is requested from the server and the physical player is never moved.
 */
public final class StashFinder extends Module {
    public static StashFinder INSTANCE;

    public record Found(BlockPos pos, TargetType type, AABB box) {}

    public final NumberSetting maxChests;
    public final NumberSetting belowY;
    public final NumberSetting radius;
    public final NumberSetting scanInterval;
    public final NumberSetting chunksPerScan;
    public final BoolSetting mergeDoubles;
    public final ModeSetting chestTypes;
    public final BoolSetting chatAlerts;
    public final BoolSetting actionBarAlerts;
    public final BoolSetting showDistance;
    public final BoolSetting highlight;
    public final BoolSetting throughWalls;
    public final NumberSetting outlineWidth;
    public final NumberSetting opacity;
    public final ColorSetting color;

    private final LinkedHashMap<Long, Found> found = new LinkedHashMap<>();
    private final Set<Long> known = new HashSet<>();
    private final Set<ChunkRef> scanned = new HashSet<>();
    private final ArrayDeque<ChunkRef> queue = new ArrayDeque<>();
    private record ChunkRef(int x, int z) {}

    private ClientLevel lastLevel;
    private int delay;
    private int centerX = Integer.MIN_VALUE, centerZ = Integer.MIN_VALUE, lastRadius = -1;
    private String lastProfile = "";
    private boolean completed;

    public StashFinder() {
        super("Stash Finder", "Scans loaded deepslate chunks for buried chests and reports their coordinates.", Category.BASE);
        INSTANCE = this;
        persistEnabled = false;

        group("Detection");
        maxChests = add(new NumberSetting("Chests To Find", 10, 1, 100, 1, " chests"));
        belowY = add(new NumberSetting("Below Y", 0, -64, 320, 1, ""));
        chestTypes = add(new ModeSetting("Chest Types", "Chests Only",
                "Chests Only", "Include Ender", "All Storage"));
        mergeDoubles = add(new BoolSetting("Merge Double Chests", true));

        group("Scanning");
        radius = add(new NumberSetting("Radius", 128, 16, 256, 8, " blocks"));
        scanInterval = add(new NumberSetting("Scan Interval", 10, 1, 100, 1, " ticks"));
        chunksPerScan = add(new NumberSetting("Chunks Per Scan", 2, 1, 8, 1, ""));

        group("Notifications");
        chatAlerts = add(new BoolSetting("Chat Alerts", true));
        actionBarAlerts = add(new BoolSetting("Action Bar Alerts", false));
        showDistance = add(new BoolSetting("Show Distance", true));

        group("Highlight");
        highlight = add(new BoolSetting("Highlight Found Chests", true));
        throughWalls = add(new BoolSetting("Through Walls", true));
        color = add(new ColorSetting("Highlight Color", 0xFFC24B));
        outlineWidth = add(new NumberSetting("Outline Width", 0.05, 0.01, 0.2, 0.01, ""));
        outlineWidth.visibleWhen(highlight::get);
        opacity = add(new NumberSetting("Outline Opacity", 90, 5, 100, 1, "%"));
        opacity.visibleWhen(highlight::get);
    }

    @Override
    public void onEnable() {
        reset();
    }

    @Override
    public void onDisable() {
        reset();
    }

    private void reset() {
        found.clear();
        known.clear();
        scanned.clear();
        queue.clear();
        lastLevel = null;
        delay = 0;
        centerX = Integer.MIN_VALUE;
        centerZ = Integer.MIN_VALUE;
        lastRadius = -1;
        lastProfile = profile();
        completed = false;
    }

    private String profile() {
        return maxChests.getInt() + "/" + belowY.getInt() + "/" + chestTypes.getMode()
                + "/" + mergeDoubles.get() + "/" + (int) radius.get();
    }

    private boolean accepts(TargetType type) {
        if (type == null) return false;
        return switch (chestTypes.getMode()) {
            case "Include Ender" -> type == TargetType.CHEST || type == TargetType.TRAPPED_CHEST
                    || type == TargetType.ENDER_CHEST;
            case "All Storage" -> type.isStorage();
            default -> type == TargetType.CHEST || type == TargetType.TRAPPED_CHEST;
        };
    }

    private TargetType match(BlockState state) {
        TargetType type = TargetType.ofScanBlock(state);
        return accepts(type) ? type : null;
    }

    /** For a connected chest, only report the lower-coordinate half so a double chest counts once. */
    private boolean canonical(BlockPos pos, BlockState state) {
        if (!mergeDoubles.get() || !state.hasProperty(ChestBlock.TYPE)) return true;
        if (state.getValue(ChestBlock.TYPE) == ChestType.SINGLE) return true;
        BlockPos other = pos.relative(ChestBlock.getConnectedDirection(state));
        return !(other.getX() < pos.getX() || (other.getX() == pos.getX() && other.getZ() < pos.getZ()));
    }

    private static String label(TargetType type) {
        return switch (type) {
            case CHEST -> "Chest";
            case TRAPPED_CHEST -> "Trapped chest";
            case ENDER_CHEST -> "Ender chest";
            case BARREL -> "Barrel";
            case SHULKER -> "Shulker box";
            case DROPPER -> "Dropper";
            case DISPENSER -> "Dispenser";
            case HOPPER -> "Hopper";
            default -> type.label;
        };
    }

    @Override
    public void onTick(Minecraft mc) {
        if (mc.level == null || mc.player == null) {
            reset();
            return;
        }
        if (lastLevel != mc.level) {
            reset();
            lastLevel = mc.level;
        }
        if (!profile().equals(lastProfile)) {
            reset();
            lastLevel = mc.level;
        }

        int cap = maxChests.getInt();
        if (found.size() >= cap) {
            if (!completed) {
                completed = true;
                alert(mc, "[Nimbus] Stash Finder: " + found.size() + " found at the coordinates above."
                        + " Toggle off and on to scan again.", true);
            }
            return;
        }

        int cx = Mth.floor(mc.player.getX()) >> 4;
        int cz = Mth.floor(mc.player.getZ()) >> 4;
        int chunks = (int) Math.ceil(radius.get() / 16.0);
        // Rebuild whenever the queue drains so newly loaded chunks are picked up too.
        if (queue.isEmpty()) {
            centerX = cx;
            centerZ = cz;
            lastRadius = chunks;
            List<ChunkRef> order = new ArrayList<>();
            for (int dx = -chunks; dx <= chunks; dx++) {
                for (int dz = -chunks; dz <= chunks; dz++) {
                    ChunkRef ref = new ChunkRef(cx + dx, cz + dz);
                    if (mc.level.getChunkSource().getChunkNow(ref.x, ref.z) != null && scanned.add(ref)) {
                        order.add(ref);
                    }
                }
            }
            order.sort(Comparator.comparingInt((ChunkRef c) ->
                    (c.x - cx) * (c.x - cx) + (c.z - cz) * (c.z - cz)));
            queue.addAll(order);
        }

        if (++delay < scanInterval.getInt()) return;
        delay = 0;
        for (int i = 0; i < chunksPerScan.getInt() && !queue.isEmpty() && found.size() < cap; i++) {
            ChunkRef ref = queue.removeFirst();
            LevelChunk chunk = mc.level.getChunkSource().getChunkNow(ref.x, ref.z);
            if (chunk != null) scanChunk(mc, chunk, ref);
        }
    }

    private void scanChunk(Minecraft mc, LevelChunk chunk, ChunkRef ref) {
        ClientLevel level = mc.level;
        int cap = maxChests.getInt();
        int maxY = belowY.getInt();
        double rSq = radius.get() * radius.get();
        Vec3 player = mc.player.position();
        LevelChunkSection[] sections = chunk.getSections();

        for (int si = 0; si < sections.length; si++) {
            int baseY = level.getSectionYFromSectionIndex(si) * 16;
            if (baseY > maxY) continue;
            LevelChunkSection section = sections[si];
            if (section.hasOnlyAir() || !section.maybeHas(s -> match(s) != null)) {
                continue;
            }
            for (int y = 0; y < 16; y++) {
                int worldY = baseY + y;
                if (worldY > maxY) continue;
                for (int z = 0; z < 16; z++) {
                    for (int x = 0; x < 16; x++) {
                        BlockState state = section.getBlockState(x, y, z);
                        TargetType type = match(state);
                        if (type == null) continue;
                        BlockPos pos = new BlockPos(ref.x * 16 + x, worldY, ref.z * 16 + z);
                        if (!canonical(pos, state)) continue;
                        long key = pos.asLong();
                        if (!known.add(key)) continue;
                        double dx = pos.getX() + 0.5 - player.x;
                        double dy = pos.getY() + 0.5 - player.y;
                        double dz = pos.getZ() + 0.5 - player.z;
                        if (dx * dx + dy * dy + dz * dz > rSq) {
                            known.remove(key);
                            continue;
                        }
                        found.put(key, new Found(pos, type, new AABB(pos)));
                        alert(mc, "[Nimbus] Stash " + found.size() + "/" + cap + ": " + label(type)
                                + " at X: " + pos.getX() + ", Y: " + pos.getY() + ", Z: " + pos.getZ()
                                + (showDistance.get() ? " (" + Math.round(Math.sqrt(dx * dx + dy * dy + dz * dz)) + "m away)" : ""), false);
                        if (found.size() >= cap) return;
                    }
                }
            }
        }
    }

    private void alert(Minecraft mc, String message, boolean summary) {
        if (summary && !chatAlerts.get() && !actionBarAlerts.get()) return;
        if (chatAlerts.get()) mc.player.displayClientMessage(Component.literal(message), false);
        if (actionBarAlerts.get()) mc.player.displayClientMessage(Component.literal(message), true);
    }

    public void render(Batch depth, Batch walls, Matrix4fc matrix, Vec3 cam) {
        if (!highlight.get() || found.isEmpty() || lastLevel == null) return;
        Batch batch = throughWalls.get() ? walls : depth;
        int rgb = color.getRGB();
        float r = ((rgb >> 16) & 255) / 255f;
        float g = ((rgb >> 8) & 255) / 255f;
        float b = (rgb & 255) / 255f;
        float a = opacity.getF() / 100f;
        double width = outlineWidth.get();
        for (Found entry : found.values()) {
            if (lastLevel.getChunkSource().getChunkNow(entry.pos().getX() >> 4, entry.pos().getZ() >> 4) == null) continue;
            FinderModule.outline(batch, matrix, entry.box(), width, false, 0.3, r, g, b, a);
        }
    }
}
