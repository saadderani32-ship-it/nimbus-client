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
        register(new PlayerEsp());
        register(new RegionMap());
        register(new HudModule());
        register(new SkinChanger());
        register(new Freecam());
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
                m.onTick(mc);
            }
        }
    }
}

