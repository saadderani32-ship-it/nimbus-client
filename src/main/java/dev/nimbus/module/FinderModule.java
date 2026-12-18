package dev.nimbus.module;

import java.util.ArrayList;
import java.util.EnumMap;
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
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Shared logic for modules that scan loaded block entities and highlight them.
 * Scanning happens on a tick interval; rendering reads the cached result every frame.
 */
public abstract class FinderModule extends Module {
    public record Target(BlockPos pos, TargetType type, AABB exact, AABB full) {
    }

    protected final EnumMap<TargetType, BoolSetting> typeToggle = new EnumMap<>(TargetType.class);
    protected final EnumMap<TargetType, ColorSetting> typeColor = new EnumMap<>(TargetType.class);

    // Appearance
    public ModeSetting renderMode;
    public ModeSetting boxShape;
    public ModeSetting outlineStyle;
    public NumberSetting cornerLength;
    public BoolSetting mergeDoubles;
    // Opacity
    public NumberSetting outlineOpacity;
    public NumberSetting fillOpacity;
    // Outline
    public NumberSetting outlineWidth;
    public BoolSetting scaleWithDistance;
    // Color
    public ModeSetting colorMode;
    public ColorSetting singleColor;
    public ColorSetting nearColor;
    public ColorSetting farColor;
    public NumberSetting rainbowSpeed;
    // Visibility
    public BoolSetting throughWalls;
    public NumberSetting range;
    public BoolSetting distanceFade;
    // Animation
    public BoolSetting pulse;
    public NumberSetting pulseSpeed;
    // Tracers
    public BoolSetting tracers;
    public ModeSetting tracerOrigin;
    public NumberSetting tracerOpacity;
    public NumberSetting tracerWidth;
    // Scanning
    public NumberSetting scanInterval;

    private volatile List<Target> targets = List.of();
    private final Set<Long> known = new HashSet<>();
    private ClientLevel lastLevel;
    private int timer;

    protected FinderModule(String name, String description, TargetType... types) {
        super(name, description, Category.RENDER);

        group("Targets");
        for (TargetType t : types) {
            typeToggle.put(t, add(new BoolSetting(t.label, t.defaultOn)));
        }

        group("Appearance");
        renderMode = add(new ModeSetting("Render Mode", "Both", "Outline", "Fill", "Both"));
        boxShape = add(new ModeSetting("Box Shape", "Exact", "Exact", "Full Block"));
        outlineStyle = add(new ModeSetting("Outline Style", "Solid", "Solid", "Corners"));
        outlineStyle.visibleWhen(() -> !renderMode.is("Fill"));
        cornerLength = add(new NumberSetting("Corner Length", 0.3, 0.1, 0.5, 0.05, ""));
        cornerLength.visibleWhen(() -> !renderMode.is("Fill") && outlineStyle.is("Corners"));
        mergeDoubles = add(new BoolSetting("Merge Double Chests", true));
        mergeDoubles.visibleWhen(() -> typeToggle.containsKey(TargetType.CHEST));

        group("Opacity");
        outlineOpacity = add(new NumberSetting("Outline Opacity", 90, 0, 100, 1, "%"));
        outlineOpacity.visibleWhen(() -> !renderMode.is("Fill"));
        fillOpacity = add(new NumberSetting("Fill Opacity", 20, 0, 100, 1, "%"));
        fillOpacity.visibleWhen(() -> !renderMode.is("Outline"));

        group("Outline");
        outlineWidth = add(new NumberSetting("Outline Width", 0.02, 0.005, 0.08, 0.005, ""));
        outlineWidth.visibleWhen(() -> !renderMode.is("Fill"));
        scaleWithDistance = add(new BoolSetting("Scale With Distance", true));
        scaleWithDistance.visibleWhen(() -> !renderMode.is("Fill"));

        group("Color");
        colorMode = add(new ModeSetting("Color Mode", "Per Type", "Per Type", "Single", "Rainbow", "Distance"));
        singleColor = add(new ColorSetting("Color", types.length > 0 ? types[0].defaultColor : 0xFFFFFF));
        singleColor.visibleWhen(() -> colorMode.is("Single"));
        nearColor = add(new ColorSetting("Near Color", 0xFF4040));
        nearColor.visibleWhen(() -> colorMode.is("Distance"));
        farColor = add(new ColorSetting("Far Color", 0x40A0FF));
        farColor.visibleWhen(() -> colorMode.is("Distance"));
        rainbowSpeed = add(new NumberSetting("Rainbow Speed", 1.0, 0.1, 5.0, 0.1, "x"));
        rainbowSpeed.visibleWhen(() -> colorMode.is("Rainbow"));
        for (TargetType t : types) {
            ColorSetting c = add(new ColorSetting(t.label + " Color", t.defaultColor));
            c.visibleWhen(() -> colorMode.is("Per Type") && typeToggle.get(t).get());
            typeColor.put(t, c);
        }

        group("Visibility");
        throughWalls = add(new BoolSetting("Through Walls", true));
        range = add(new NumberSetting("Range", 128, 16, 256, 8, " blocks"));
        distanceFade = add(new BoolSetting("Distance Fade", true));

        group("Animation");
        pulse = add(new BoolSetting("Pulse", false));
        pulseSpeed = add(new NumberSetting("Pulse Speed", 1.5, 0.25, 6.0, 0.25, "x"));
        pulseSpeed.visibleWhen(() -> pulse.get());

        group("Tracers");
        tracers = add(new BoolSetting("Tracers", false));
        tracerOrigin = add(new ModeSetting("Tracer Origin", "Crosshair", "Crosshair", "Feet"));
        tracerOrigin.visibleWhen(() -> tracers.get());
        tracerOpacity = add(new NumberSetting("Tracer Opacity", 60, 5, 100, 1, "%"));
        tracerOpacity.visibleWhen(() -> tracers.get());
        tracerWidth = add(new NumberSetting("Tracer Width", 0.02, 0.005, 0.08, 0.005, ""));
        tracerWidth.visibleWhen(() -> tracers.get());

        group("Scanning");
        scanInterval = add(new NumberSetting("Scan Interval", 10, 1, 40, 1, " ticks"));
    }

    // ------------------------------------------------------------------ scanning

    @Override
    public void onEnable() {
        timer = Integer.MAX_VALUE / 2;
    }

    @Override
    public void onDisable() {
        targets = List.of();
        known.clear();
    }

    @Override
    public void onTick(Minecraft mc) {
        if (mc.level == null || mc.player == null) {
            targets = List.of();
            known.clear();
            lastLevel = null;
            return;
        }
        if (mc.level != lastLevel) {
            lastLevel = mc.level;
            targets = List.of();
            known.clear();
            timer = Integer.MAX_VALUE / 2;
        }
        if (++timer < scanInterval.getInt()) {
            return;
        }
        timer = 0;
        scan(mc);
    }

    private void scan(Minecraft mc) {
        ClientLevel level = mc.level;
        Vec3 p = mc.player.position();
        double r = range.get();
        double rSq = r * r;
        int chunkRadius = ((int) r >> 4) + 1;
        int pcx = Mth.floor(p.x) >> 4;
        int pcz = Mth.floor(p.z) >> 4;

        List<Target> out = new ArrayList<>();
        Set<BlockPos> done = new HashSet<>();

        for (int cx = pcx - chunkRadius; cx <= pcx + chunkRadius; cx++) {
            for (int cz = pcz - chunkRadius; cz <= pcz + chunkRadius; cz++) {
                LevelChunk chunk = level.getChunkSource().getChunkNow(cx, cz);
                if (chunk == null) {
                    continue;
                }
                for (BlockEntity be : chunk.getBlockEntities().values()) {
                    TargetType type = TargetType.of(be);
                    if (type == null) {
                        continue;
                    }
                    BoolSetting toggle = typeToggle.get(type);
                    if (toggle == null || !toggle.get()) {
                        continue;
                    }
                    BlockPos pos = be.getBlockPos();
                    if (pos.distToCenterSqr(p.x, p.y, p.z) > rSq) {
                        continue;
                    }
                    if (!done.add(pos)) {
                        continue;
                    }
                    out.add(makeTarget(level, be, type, done));
                }
            }
        }

        List<Target> fresh = new ArrayList<>();
        for (Target t : out) {
            if (known.add(t.pos().asLong())) {
                fresh.add(t);
            }
        }
        known.retainAll(out.stream().map(t -> t.pos().asLong()).collect(java.util.stream.Collectors.toSet()));
        targets = List.copyOf(out);
        if (!fresh.isEmpty()) {
            onNewTargets(mc, fresh);
        }
    }

    private Target makeTarget(ClientLevel level, BlockEntity be, TargetType type, Set<BlockPos> done) {
        BlockPos pos = be.getBlockPos();
        BlockState state = be.getBlockState();
        AABB full = new AABB(pos);
        AABB exact = shapeBox(level, state, pos);

        boolean chest = type == TargetType.CHEST || type == TargetType.TRAPPED_CHEST;
        if (chest && mergeDoubles.get() && state.hasProperty(ChestBlock.TYPE)
                && state.getValue(ChestBlock.TYPE) != ChestType.SINGLE) {
            BlockPos other = pos.relative(ChestBlock.getConnectedDirection(state));
            BlockState otherState = level.getBlockState(other);
            if (otherState.getBlock() == state.getBlock()) {
                exact = exact.minmax(shapeBox(level, otherState, other));
                full = full.minmax(new AABB(other));
                done.add(other);
            }
        }
        return new Target(pos, type, exact, full);
    }

    private static AABB shapeBox(ClientLevel level, BlockState state, BlockPos pos) {
        VoxelShape shape = state.getShape(level, pos);
        if (shape.isEmpty()) {
            return new AABB(pos);
        }
        return shape.bounds().move(pos);
    }

    /** Called with targets that were not present in the previous scan. */
    protected void onNewTargets(Minecraft mc, List<Target> fresh) {
    }

    // ------------------------------------------------------------------ rendering

    public void render(Batch depth, Batch walls, Matrix4fc m, Vec3 cam, Vec3 look, Vec3 feet) {
        List<Target> list = targets;
        if (list.isEmpty()) {
            return;
        }

        Batch main = throughWalls.get() ? walls : depth;
        boolean doFill = !renderMode.is("Outline");
        boolean doOutline = !renderMode.is("Fill");
        boolean exactShape = boxShape.is("Exact");
        boolean corners = outlineStyle.is("Corners");
        double maxRange = range.get();
        double timeSec = System.currentTimeMillis() / 1000.0;

        float pulseMul = 1f;
        if (pulse.get()) {
            pulseMul = 0.65f + 0.35f * (float) Math.sin(timeSec * pulseSpeed.get() * Math.PI * 2.0);
        }

        float outlineA = outlineOpacity.getF() / 100f;
        float fillA = fillOpacity.getF() / 100f;
        float tracerA = tracerOpacity.getF() / 100f;

        for (Target t : list) {
            if (lastLevel == null || lastLevel.getChunkSource().getChunkNow(t.pos().getX() >> 4, t.pos().getZ() >> 4) == null) continue;
            BoolSetting toggle = typeToggle.get(t.type());
            if (toggle == null || !toggle.get()) continue;
            AABB box = exactShape ? t.exact() : t.full();
            double cx = (box.minX + box.maxX) * 0.5;
            double cy = (box.minY + box.maxY) * 0.5;
            double cz = (box.minZ + box.maxZ) * 0.5;
            double dist = Math.sqrt((cx - cam.x) * (cx - cam.x) + (cy - cam.y) * (cy - cam.y)
                    + (cz - cam.z) * (cz - cam.z));
            if (dist > maxRange) {
                continue;
            }

            float fade = 1f;
            if (distanceFade.get()) {
                fade = (float) Mth.clamp((maxRange - dist) / (maxRange * 0.35), 0.0, 1.0);
            }
            float mul = fade * pulseMul;

            int rgb = colorFor(t, dist, maxRange, timeSec);
            float r = ((rgb >> 16) & 255) / 255f;
            float g = ((rgb >> 8) & 255) / 255f;
            float b = (rgb & 255) / 255f;

            if (doFill) {
                double e = 0.002;
                main.box(m, box.minX - e, box.minY - e, box.minZ - e, box.maxX + e, box.maxY + e, box.maxZ + e,
                        r, g, b, fillA * mul);
            }
            if (doOutline) {
                double w = outlineWidth.get();
                if (scaleWithDistance.get()) {
                    w *= Math.max(1.0, dist / 12.0);
                }
                outline(main, m, box, w, corners, cornerLength.get(), r, g, b, outlineA * mul);
            }
            if (tracers.get()) {
                tracer(walls, m, cam, look, feet, cx, cy, cz, r, g, b, tracerA * fade);
            }
        }
    }

    private int colorFor(Target t, double dist, double maxRange, double timeSec) {
        if (colorMode.is("Single")) {
            return singleColor.getRGB();
        }
        if (colorMode.is("Rainbow")) {
            double hue = timeSec * rainbowSpeed.get() * 0.1
                    + (t.pos().getX() + t.pos().getZ()) * 0.01;
            hue = hue - Math.floor(hue);
            return Mth.hsvToRgb((float) hue, 0.75f, 1f) & 0xFFFFFF;
        }
        if (colorMode.is("Distance")) {
            float f = (float) Mth.clamp(dist / maxRange, 0.0, 1.0);
            return lerpRgb(nearColor.getRGB(), farColor.getRGB(), f);
        }
        ColorSetting c = typeColor.get(t.type());
        return c != null ? c.getRGB() : 0xFFFFFF;
    }

    private static int lerpRgb(int a, int b, float t) {
        int r = (int) Mth.lerp(t, (a >> 16) & 255, (b >> 16) & 255);
        int g = (int) Mth.lerp(t, (a >> 8) & 255, (b >> 8) & 255);
        int bl = (int) Mth.lerp(t, a & 255, b & 255);
        return (r << 16) | (g << 8) | bl;
    }

    /** Outline built from thin cuboids, so thickness is a plain world-space value. */
    private static void outline(Batch b, Matrix4fc m, AABB box, double w, boolean corners, double frac,
                                float r, float g, float bl, float a) {
        double x0 = box.minX, y0 = box.minY, z0 = box.minZ;
        double x1 = box.maxX, y1 = box.maxY, z1 = box.maxZ;
        double[] ys = {y0, y1};
        double[] zs = {z0, z1};
        double[] xs = {x0, x1};

        for (double y : ys) {
            for (double z : zs) {
                segment(b, m, x0, y, z, x1, y, z, w, corners, frac, r, g, bl, a);
            }
        }
        for (double x : xs) {
            for (double z : zs) {
                segment(b, m, x, y0, z, x, y1, z, w, corners, frac, r, g, bl, a);
            }
        }
        for (double x : xs) {
            for (double y : ys) {
                segment(b, m, x, y, z0, x, y, z1, w, corners, frac, r, g, bl, a);
            }
        }
    }

    private static void segment(Batch b, Matrix4fc m,
                                double ax, double ay, double az, double bx, double by, double bz,
                                double w, boolean corners, double frac,
                                float r, float g, float bl, float a) {
        if (!corners) {
            bar(b, m, ax, ay, az, bx, by, bz, w, r, g, bl, a);
            return;
        }
        double dx = (bx - ax) * frac, dy = (by - ay) * frac, dz = (bz - az) * frac;
        bar(b, m, ax, ay, az, ax + dx, ay + dy, az + dz, w, r, g, bl, a);
        bar(b, m, bx - dx, by - dy, bz - dz, bx, by, bz, w, r, g, bl, a);
    }

    private static void bar(Batch b, Matrix4fc m,
                            double ax, double ay, double az, double bx, double by, double bz,
                            double w, float r, float g, float bl, float a) {
        double h = w * 0.5;
        b.box(m, Math.min(ax, bx) - h, Math.min(ay, by) - h, Math.min(az, bz) - h,
                Math.max(ax, bx) + h, Math.max(ay, by) + h, Math.max(az, bz) + h, r, g, bl, a);
    }

    /** A flat ribbon from the crosshair (or feet) to the target center. */
    private void tracer(Batch b, Matrix4fc m, Vec3 cam, Vec3 look, Vec3 feet,
                        double tx, double ty, double tz, float r, float g, float bl, float a) {
        Vec3 start = tracerOrigin.is("Feet")
                ? new Vec3(feet.x, feet.y + 0.1, feet.z)
                : cam.add(look.scale(0.5));
        Vec3 d = new Vec3(tx - start.x, ty - start.y, tz - start.z);
        if (d.lengthSqr() < 1.0e-4) {
            return;
        }
        Vec3 side = d.cross(look);
        if (side.lengthSqr() < 1.0e-6) {
            side = d.cross(new Vec3(0, 1, 0));
            if (side.lengthSqr() < 1.0e-6) {
                return;
            }
        }
        side = side.normalize();
        double width = tracerWidth.get() * 0.5;
        // Widen toward the target so distant tracers retain readable screen thickness.
        Vec3 endSide = side.scale(width * Math.max(1.0, d.length() / 12.0));
        side = side.scale(width * 0.5);

        b.quad(m,
                start.x - side.x, start.y - side.y, start.z - side.z,
                start.x + side.x, start.y + side.y, start.z + side.z,
                tx + endSide.x, ty + endSide.y, tz + endSide.z,
                tx - endSide.x, ty - endSide.y, tz - endSide.z,
                r, g, bl, a);
        // A second perpendicular ribbon keeps the tracer visible in edge-on camera views.
        Vec3 cross = d.cross(side);
        if(cross.lengthSqr()>1.0e-10){
            cross=cross.normalize();
            Vec3 begin=cross.scale(width*.5), end=cross.scale(width*Math.max(1,d.length()/12));
            b.quad(m,start.x-begin.x,start.y-begin.y,start.z-begin.z,
                start.x+begin.x,start.y+begin.y,start.z+begin.z,
                tx+end.x,ty+end.y,tz+end.z,tx-end.x,ty-end.y,tz-end.z,r,g,bl,a);
        }
    }
}

