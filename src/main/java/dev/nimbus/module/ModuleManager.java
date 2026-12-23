package dev.nimbus.module;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.client.Minecraft;

public final class ModuleManager {
    private static final List<Module> MODULES = new ArrayList<>();
    private static final List<FinderModule> FINDERS = new ArrayList<>();

    private ModuleManager() {
    }

    public static void init() {
        register(new StorageFinder());
        register(new SpawnerFinder());
        register(new SusChunkFinder());
        register(new StashFinder());
        register(new HoleEsp());
        register(new LightFinder());
        register(new RtpBaseFinder());
        register(new FakeStats());
        register(new TargetFinder("Chest ESP","Highlights chest blocks.",TargetType.CHEST,TargetType.TRAPPED_CHEST,TargetType.ENDER_CHEST));
        register(new TargetFinder("Shulker ESP","Highlights placed shulker boxes.",TargetType.SHULKER));
        register(new TargetFinder("Block ESP","Highlights selected utility blocks.",TargetType.LEVER,TargetType.PISTON,TargetType.STICKY_PISTON,TargetType.DROPPER,TargetType.DISPENSER,TargetType.HOPPER));
        register(new TargetFinder("Portal ESP","Highlights portal blocks and gateways.",TargetType.NETHER_PORTAL,TargetType.END_PORTAL,TargetType.END_GATEWAY));
        register(new Waypoints());
        register(new CoordinateHud());
        register(new EntityVisuals("Entity ESP",EntityVisuals.Kind.MOBS));
        register(new EntityVisuals("Item ESP",EntityVisuals.Kind.ITEMS));
        register(new EntityVisuals("Tracers",EntityVisuals.Kind.TRACERS));
        register(new EntityVisuals("Nametags",EntityVisuals.Kind.NAMES));
        register(new EntityVisuals("Distance Display",EntityVisuals.Kind.DISTANCE));
        register(new BrightnessModule());
        register(new PlayerEsp());
        register(new PlayerRadar());
        register(new EquipmentHud(true));
        register(new EquipmentHud(false));
        register(new DirectionHud());
        register(new RegionMap());
        register(new HudModule());
        register(new SkinChanger());
        register(new Freecam());
        register(new NoFog());
        register(new CustomCamera());
        register(new FastBreak());
        register(new ConfigManager());
        register(new InterfaceModule());
    }

    private static void register(Module m) {
        MODULES.add(m);
        if (m instanceof FinderModule f) {
            FINDERS.add(f);
        }
    }

    public static List<Module> all() {
        return MODULES;
    }

    public static List<FinderModule> finders() {
        return FINDERS;
    }

    public static List<Module> in(Category category) {
        List<Module> out = new ArrayList<>();
        for (Module m : MODULES) {
            if (m.category == category) {
                out.add(m);
            }
        }
        return out;
    }

    public static void tick(Minecraft mc) {
        for (Module m : MODULES) {
            if (m.isEnabled()) {
                if (m.localOnly && !WorldScope.local(mc)) m.setEnabled(false);
                else m.onTick(mc);
            }
        }
    }
}

