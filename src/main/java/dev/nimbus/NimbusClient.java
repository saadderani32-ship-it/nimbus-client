package dev.nimbus;

import dev.nimbus.module.ModuleManager;
import dev.nimbus.render.ButterflyKnifeAnimator;
import dev.nimbus.render.EspRenderer;
import dev.nimbus.render.HudRenderer;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class NimbusClient implements ClientModInitializer {
    public static final String MOD_ID = "nimbus";
    public static final String NAME = "Nimbus";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    @Override
    public void onInitializeClient() {
        ModuleManager.init();
        Config.load();
        Keybinds.init();
        HudRenderer.init();
        EspRenderer.init();
        Runtime.getRuntime().addShutdownHook(new Thread(Config::save));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            Keybinds.tick(client);
            ButterflyKnifeAnimator.clientTick();
            ModuleManager.tick(client);
        });
    }
}
