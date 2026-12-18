package dev.nimbus;

import java.util.LinkedHashMap;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.mojang.blaze3d.platform.InputConstants;

import dev.nimbus.gui.ClickGuiScreen;
import dev.nimbus.module.Module;
import dev.nimbus.module.ModuleManager;
import dev.nimbus.render.EspRenderer;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

public class NimbusClient implements ClientModInitializer {
    public static final String MOD_ID = "nimbus";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    @Override
    public void onInitializeClient() {
        ModuleManager.init();
        Config.load();
        EspRenderer.init();
        dev.nimbus.render.HudRenderer.init();

        KeyMapping.Category category = KeyMapping.Category.register(
                Identifier.fromNamespaceAndPath(MOD_ID, "main"));

        KeyMapping openGui = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "key.nimbus.open_gui", InputConstants.Type.KEYSYM, InputConstants.KEY_RSHIFT, category));

        // One rebindable (unbound by default) toggle key per module, listed in Options > Controls.
        Map<Module, KeyMapping> toggles = new LinkedHashMap<>();
        for (Module m : ModuleManager.all()) {
            if (m.toggleable) {
                toggles.put(m, KeyBindingHelper.registerKeyBinding(new KeyMapping(
                        "key.nimbus.toggle." + m.id(), InputConstants.Type.KEYSYM, -1, category)));
            }
        }

        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            while (openGui.consumeClick()) {
                if (mc.screen == null) {
                    mc.setScreen(new ClickGuiScreen());
                }
            }
            toggles.forEach((module, key) -> {
                while (key.consumeClick()) {
                    module.toggle();
                    if (mc.player != null) {
                        mc.player.displayClientMessage(Component.literal(
                                module.name + ": " + (module.isEnabled() ? "ON" : "OFF")), true);
                    }
                }
            });
            ModuleManager.tick(mc);
        });

        ClientLifecycleEvents.CLIENT_STOPPING.register(mc -> Config.save());
        LOGGER.info("Nimbus Client loaded");
    }
}

