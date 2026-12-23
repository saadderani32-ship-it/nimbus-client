package dev.nimbus.module;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.joml.Matrix4fc;

import dev.nimbus.render.Batch;
import dev.nimbus.setting.BoolSetting;
import dev.nimbus.setting.ColorSetting;
import dev.nimbus.setting.NumberSetting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Highlights vertical "holes" (player-dug straight-down shafts) in loaded chunks.
 * A hole is an air column (min depth) that reaches sky/open-air above and goes down into terrain.
 */
public final class HoleEsp extends Module {
    public static HoleEsp INSTANCE;

    public record Hole(BlockPos top, int depth, AABB box) {}

    public final NumberSetting minDepth;
    public final NumberSetting radius;
    public final NumberSetting scanInterval;
    public final NumberSetting maxHoles;
    public final BoolSetting throughWalls;
    public final BoolSetting showDepth;
    public final NumberSetting outlineWidth;
    public final NumberSetting opacity;
    public final NumberSetting fillOpacity;
    public final ColorSetting color;

    private volatile List<Hole> holes = List.of();
    private ClientLevel lastLevel;
    private int timer;
    private int lastCx = Integer.MIN_VALUE, lastCz = Integer.MIN_VALUE, lastRadius = -1;
    private String lastProfile = "";

    public HoleEsp() {
        super("Hole ESP", "Highlights vertical holes/shafts dug straight down (loaded chunks).", Category.BASE);
        INSTANCE = this;
        persistEnabled = false;

        group("Detection");
        minDepth = add(new NumberSetting("Min Depth", 2, 2, 64, 1, " blocks"));
        radius = add(new NumberSetting("Radius", 96, 16, 256, 8, " blocks"));
        maxHoles = add(new NumberSetting("Max Holes", 200, 20, 1000, 10, ""));
        scanInterval = add(new NumberSetting("Scan Interval", 20, 5, 100, 1, " ticks"));

        group("Highlight");
        color = add(new ColorSetting("Color", 0xFF3B3B));
        throughWalls = add(new BoolSetting("Through Walls", true));
        showDepth = add(new BoolSetting("Depth In List", true)); // reserved for future UI; harmless
        outlineWidth = add(new NumberSetting("Outline Width", 0.03, 0.005, 0.1, 0.005, ""));
        opacity = add(new NumberSetting("Outline Opacity", 95, 5, 100, 1, "%"));
        fillOpacity = add(new NumberSetting("Fill Opacity", 15, 0, 100, 1, "%"));
    }

    @Override
    public void onEnable() {
        timer = Integer.MAX_VALUE / 2;
        holes = List.of();
        lastLevel = null;
        lastProfile = profile();
    }

    @Override
    public void onDisable() {
        holes = List.of();
        lastLevel = null;
    }

    private String profile() {
        return minDepth.getInt() + "/" + (int)radius.get() + "/" + maxHoles.getInt();
    }

    @Override
    public void onTick(Minecraft mc) {
        if (mc.level == null || mc.player == null) { holes = List.of(); lastLevel = null; return; }
        if (mc.level != lastLevel) { lastLevel = mc.level; holes = List.of(); timer = Integer.MAX_VALUE / 2; lastProfile = profile(); }
        if (!profile().equals(lastProfile)) { lastProfile = profile(); holes = List.of(); timer = Integer.MAX_VALUE / 2; }
        if (++timer < scanInterval.getInt()) return;
        timer = 0;
        scan(mc);
    }

    private static boolean passable(BlockState s) {
        if (s.isAir()) return true;
        // treat common non-solid plants/fluids as not a dug shaft body; we want air/void-like shafts
        return false;
    }

    private static boolean solidish(BlockState s) {
        return !s.isAir();
    }

    private void scan(Minecraft mc) {
        ClientLevel level = mc.level;
        Vec3 p = mc.player.position();
        int minD = minDepth.getInt();
        int rBlocks = (int) radius.get();
        double rSq = (double) rBlocks * rBlocks;
        int pcx = Mth.floor(p.x) >> 4;
        int pcz = Mth.floor(p.z) >> 4;
        int chunkR = (rBlocks >> 4) + 1;
        int dimMin = level.dimensionType().minY();
        int dimMax = (level.dimensionType().minY() + level.dimensionType().height()); // exclusive

        List<Hole> found = new ArrayList<>();
        Set<Long> seenTop = new HashSet<>();

        for (int cx = pcx - chunkR; cx <= pcx + chunkR; cx++) {
            for (int cz = pcz - chunkR; cz <= pcz + chunkR; cz++) {
                LevelChunk chunk = level.getChunkSource().getChunkNow(cx, cz);
                if (chunk == null) continue;
                int baseX = cx * 16;
                int baseZ = cz * 16;
                for (int lx = 0; lx < 16; lx++) {
                    for (int lz = 0; lz < 16; lz++) {
                        int x = baseX + lx;
                        int z = baseZ + lz;
                        double dx = (x + 0.5) - p.x;
                        double dz = (z + 0.5) - p.z;
                        if (dx * dx + dz * dz > rSq) continue;

                        int top = Math.min(dimMax - 1, Mth.floor(p.y) + 48);
                        int bottomLimit = Math.max(dimMin, Mth.floor(p.y) - rBlocks);
                        // scan downward to find air columns
                        int y = top;
                        while (y >= bottomLimit) {
                            BlockPos pos = new BlockPos(x, y, z);
                            BlockState s = level.getBlockState(pos);
                            if (!s.isAir()) { y--; continue; }
                            // found air; determine if this is a top-of-shaft (above is air reaching surface-ish / open)
                            int airTop = y;
                            // extend up to see if it reaches open air (air up to near world top or a big run)
                            int up = airTop;
                            while (up + 1 < dimMax && level.getBlockState(new BlockPos(x, up + 1, z)).isAir()) up++;
                            // extend down for shaft depth
                            int down = airTop;
                            while (down - 1 >= dimMin && level.getBlockState(new BlockPos(x, down - 1, z)).isAir()) down--;
                            int depth = airTop - down + 1;
                            boolean openAbove = up >= airTop + 1; // at least 2 air high including/above
                            // qualify as a dug-down hole: has some depth, open above, and has solid around at some level (not just open cave sky everywhere)
                            if (depth >= minD && openAbove) {
                                // require solid ground adjacent at top-ish to look like a shaft (reduces cave noise)
                                int solidSides = 0;
                                BlockPos topPos = new BlockPos(x, airTop, z);
                                if (solidish(level.getBlockState(topPos.north()))) solidSides++;
                                if (solidish(level.getBlockState(topPos.south()))) solidSides++;
                                if (solidish(level.getBlockState(topPos.west()))) solidSides++;
                                if (solidish(level.getBlockState(topPos.east()))) solidSides++;
                                if (solidSides >= 2) {
                                    BlockPos keyPos = new BlockPos(x, down, z); // bottom as key
                                    long key = keyPos.asLong();
                                    if (seenTop.add(key)) {
                                        AABB box = new AABB(x, down, z, x + 1, airTop + 1, z + 1);
                                        found.add(new Hole(new BlockPos(x, airTop, z), depth, box));
                                    }
                                }
                            }
                            // skip below this air run
                            y = down - 1;
                        }
                    }
                }
            }
        }

        found.sort(Comparator.comparingDouble(h -> {
            double dx = (h.box.minX + 0.5) - p.x;
            double dy = (h.box.minY + h.box.maxY) * 0.5 - p.y;
            double dz = (h.box.minZ + 0.5) - p.z;
            return dx*dx + dy*dy + dz*dz;
        }));
        if (found.size() > maxHoles.getInt()) found = new ArrayList<>(found.subList(0, maxHoles.getInt()));
        holes = List.copyOf(found);
    }

    public void render(Batch depth, Batch walls, Matrix4fc matrix, Vec3 cam) {
        List<Hole> list = holes;
        if (list.isEmpty() || lastLevel == null) return;
        Batch batch = throughWalls.get() ? walls : depth;
        int rgb = color.getRGB();
        float r = ((rgb >> 16) & 255) / 255f;
        float g = ((rgb >> 8) & 255) / 255f;
        float b = (rgb & 255) / 255f;
        float oa = opacity.getF() / 100f;
        float fa = fillOpacity.getF() / 100f;
        double w = outlineWidth.get();
        for (Hole h : list) {
            if (lastLevel.getChunkSource().getChunkNow(((int)h.box.minX) >> 4, ((int)h.box.minZ) >> 4) == null) continue;
            AABB box = h.box;
            if (fa > 0.001f) {
                batch.box(matrix, box.minX, box.minY, box.minZ, box.maxX, box.maxY, box.maxZ, r, g, b, fa);
            }
            FinderModule.outline(batch, matrix, box, w, false, 0.3, r, g, b, oa);
        }
    }

    public int renderHud(net.minecraft.client.gui.GuiGraphics g, Minecraft mc, int bottom) {
        // no panel by default; keep simple
        return bottom;
    }
}
