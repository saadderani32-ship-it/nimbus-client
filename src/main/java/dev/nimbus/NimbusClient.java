package dev.nimbus;

import dev.nimbus.module.ModuleManager;
import dev.nimbus.render.ButterflyKnifeAnimator;
import dev.nimbus.render.ClickGui;
import dev.nimbus.render.EspRenderer;
import dev.nimbus.render.HudRenderer;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;

public final class NimbusClient implements ClientModInitializer {
    public static final String MOD_ID = "nimbus";
    public static final String NAME = "Nimbus";

    @Override
    public void onInitializeClient() {
        ModuleManager.init();
        Config.load();
        Keybinds.init();
        ClickGui.init();
        HudRenderer.init();
        EspRenderer.init();
        Runtime.getRuntime().addShutdownHook(new Thread(Config::save));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            Keybinds.tick(client);
            ButterflyKnifeAnimator.clientTick();
            ModuleManager.tick();
        });
    }
}
