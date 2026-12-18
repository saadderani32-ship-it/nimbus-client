package dev.nimbus;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import dev.nimbus.module.Module;
import dev.nimbus.module.ModuleManager;
import dev.nimbus.setting.Setting;
import net.fabricmc.loader.api.FabricLoader;

/** Saves module state and every setting to config/nimbus.json. */
public final class Config {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private Config() {
    }

    private static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve("nimbus.json");
    }

    public static void save() {
        JsonObject root = new JsonObject();
        for (Module m : ModuleManager.all()) {
            JsonObject mo = new JsonObject();
            mo.addProperty("enabled", m.persistEnabled && m.isEnabled());
            JsonObject so = new JsonObject();
            for (Setting s : m.settings) {
                s.save(so);
            }
            mo.add("settings", so);
            root.add(m.name, mo);
        }
        try {
            Files.createDirectories(file().getParent());
            Path temporary = file().resolveSibling("nimbus.json.tmp");
            Files.writeString(temporary, GSON.toJson(root));
            try {
                Files.move(temporary, file(), java.nio.file.StandardCopyOption.REPLACE_EXISTING, java.nio.file.StandardCopyOption.ATOMIC_MOVE);
            } catch (java.nio.file.AtomicMoveNotSupportedException e) {
                Files.move(temporary, file(), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException e) {
            NimbusClient.LOGGER.warn("Could not save config", e);
        }
    }

    public static void load() {
        Path f = file();
        if (!Files.exists(f)) {
            return;
        }
        try {
            JsonObject root = JsonParser.parseString(Files.readString(f)).getAsJsonObject();
            for (Module m : ModuleManager.all()) {
                if (!root.has(m.name)) {
                    continue;
                }
                JsonObject mo = root.getAsJsonObject(m.name);
                if (mo.has("settings")) {
                    JsonObject so = mo.getAsJsonObject("settings");
                    for (Setting s : m.settings) {
                        s.load(so);
                    }
                }
                if (m.toggleable && m.persistEnabled && mo.has("enabled")) {
                    m.setEnabled(mo.get("enabled").getAsBoolean());
                }
            }
        } catch (Exception e) {
            NimbusClient.LOGGER.warn("Could not read config, using defaults", e);
        }
    }
}

