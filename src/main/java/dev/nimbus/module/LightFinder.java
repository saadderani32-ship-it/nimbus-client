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
import dev.nimbus.setting.ModeSetting;
import dev.nimbus.setting.NumberSetting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Finds light sources (block light) in loaded chunks, including underground/through walls.
 * Scans for blocks that emit light.
 */
public final class LightFinder extends Module {
    public static LightFinder INSTANCE;

    public record LightHit(BlockPos pos, int level, AABB box) {}

    public final NumberSetting minLight;
    public final NumberSetting radius;
    public final NumberSetting scanInterval;
    public final NumberSetting maxResults;
    public final BoolSetting throughWalls;
    public final BoolSetting showLevel;
    public final ModeSetting mode;
    public final NumberSetting outlineWidth;
    public final NumberSetting opacity;
    public final NumberSetting fillOpacity;
    public final ColorSetting color;

    private volatile List<LightHit> hits = List.of();
    private ClientLevel lastLevel;
    private int timer;

    public LightFinder() {
        super("Light Finder", "Finds light sources (torches, lamps, etc.) through walls/underground.", Category.BASE);
        INSTANCE = this;
        persistEnabled = false;

        group("Detection");
        minLight = add(new NumberSetting("Min Light Level", 8, 1, 15, 1, ""));
        radius = add(new NumberSetting("Radius", 96, 16, 256, 8, " blocks"));
        maxResults = add(new NumberSetting("Max Results", 200, 20, 1000, 10, ""));
        scanInterval = add(new NumberSetting("Scan Interval", 20, 5, 100, 1, " ticks"));
        mode = add(new ModeSetting("Detect", "Emitting Blocks", "Emitting Blocks", "Lit Air Spaces"));

        group("Highlight");
        color = add(new ColorSetting("Color", 0xFFE66A));
        throughWalls = add(new BoolSetting("Through Walls", true));
        showLevel = add(new BoolSetting("Show Light Level", false));
        outlineWidth = add(new NumberSetting("Outline Width", 0.025, 0.005, 0.1, 0.005, ""));
        opacity = add(new NumberSetting("Outline Opacity", 90, 5, 100, 1, "%"));
        fillOpacity = add(new NumberSetting("Fill Opacity", 20, 0, 100, 1, "%"));
    }

    @Override public void onEnable() { timer = Integer.MAX_VALUE / 2; hits = List.of(); lastLevel = null; }
    @Override public void onDisable() { hits = List.of(); lastLevel = null; }

    @Override
    public void onTick(Minecraft mc) {
        if (mc.level == null || mc.player == null) { hits = List.of(); lastLevel = null; return; }
        if (mc.level != lastLevel) { lastLevel = mc.level; hits = List.of(); timer = Integer.MAX_VALUE / 2; }
        if (++timer < scanInterval.getInt()) return;
        timer = 0;
        scan(mc);
    }

    private void scan(Minecraft mc) {
        ClientLevel level = mc.level;
        Vec3 p = mc.player.position();
        int minL = minLight.getInt();
        int rBlocks = (int) radius.get();
        double rSq = (double) rBlocks * rBlocks;
        int pcx = Mth.floor(p.x) >> 4;
        int pcz = Mth.floor(p.z) >> 4;
        int chunkR = (rBlocks >> 4) + 1;
        int minY = Math.max(level.dimensionType().minY(), Mth.floor(p.y) - rBlocks);
        int maxY = Math.min((level.dimensionType().minY() + level.dimensionType().height()) - 1, Mth.floor(p.y) + rBlocks);

        List<LightHit> found = new ArrayList<>();
        boolean litAir = mode.is("Lit Air Spaces");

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
                        for (int y = minY; y <= maxY; y++) {
                            double dy = (y + 0.5) - p.y;
                            if (dx*dx + dy*dy + dz*dz > rSq) continue;
                            BlockPos pos = new BlockPos(x, y, z);
                            BlockState state = level.getBlockState(pos);
                            int emission = 0;
                            try { emission = state.getLightEmission(); } catch (Throwable ignored) {}
                            if (!litAir) {
                                if (emission >= minL) {
                                    found.add(new LightHit(pos.immutable(), emission, new AABB(pos)));
                                }
                            } else {
                                if (!state.isAir()) continue;
                                int bl = 0;
                                try { bl = level.getBrightness(LightLayer.BLOCK, pos); } catch (Throwable ignored) {}
                                if (bl >= minL) {
                                    // only mark air spaces that are meaningfully lit (skip sky-lit surface)
                                    int sky = 0;
                                    try { sky = level.getBrightness(LightLayer.SKY, pos); } catch (Throwable ignored) {}
                                    if (sky <= 0 || y < level.getSeaLevel() - 2) {
                                        found.add(new LightHit(pos.immutable(), bl, new AABB(pos)));
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // dedupe/cluster a bit by preferring stronger/closer; simple cap
        found.sort(Comparator.<LightHit>comparingInt(h -> -h.level).thenComparingDouble(h -> {
            double dx=(h.box.minX+0.5)-p.x; double dy=(h.box.minY+0.5)-p.y; double dz=(h.box.minZ+0.5)-p.z; return dx*dx+dy*dy+dz*dz;
        }));
        if (found.size() > maxResults.getInt()) found = new ArrayList<>(found.subList(0, maxResults.getInt()));
        hits = List.copyOf(found);
    }

    public void render(Batch depth, Batch walls, Matrix4fc matrix, Vec3 cam) {
        List<LightHit> list = hits;
        if (list.isEmpty() || lastLevel == null) return;
        Batch batch = throughWalls.get() ? walls : depth;
        int rgb = color.getRGB();
        float r = ((rgb >> 16) & 255) / 255f;
        float g = ((rgb >> 8) & 255) / 255f;
        float b = (rgb & 255) / 255f;
        float oa = opacity.getF() / 100f;
        float fa = fillOpacity.getF() / 100f;
        double w = outlineWidth.get();
        for (LightHit h : list) {
            if (lastLevel.getChunkSource().getChunkNow(h.pos.getX() >> 4, h.pos.getZ() >> 4) == null) continue;
            AABB box = h.box;
            if (fa > 0.001f) batch.box(matrix, box.minX, box.minY, box.minZ, box.maxX, box.maxY, box.maxZ, r, g, b, fa);
            FinderModule.outline(batch, matrix, box, w, false, 0.3, r, g, b, oa);
        }
    }
}
