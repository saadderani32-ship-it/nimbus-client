package dev.nimbus;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import dev.nimbus.module.ModuleManager;
import dev.nimbus.render.EspRenderer;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;

public class NimbusClient implements ClientModInitializer {
    public static final String MOD_ID = "nimbus";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    @Override
    public void onInitializeClient() {
        ModuleManager.init();
        Config.load();
        EspRenderer.init();
        dev.nimbus.render.HudRenderer.init();

        Keybinds.init();
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            Keybinds.tick(mc);
            ModuleManager.tick(mc);
        });

        ClientLifecycleEvents.CLIENT_STOPPING.register(mc -> {
            Config.save();
            for (var module:ModuleManager.all())
                if(module instanceof dev.nimbus.module.BrightnessModule || module instanceof dev.nimbus.module.CustomCamera)
                    module.setEnabled(false);
        });
        LOGGER.info("Nimbus Client loaded");
    }
}

