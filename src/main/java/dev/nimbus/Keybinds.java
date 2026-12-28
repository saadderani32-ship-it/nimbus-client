package dev.nimbus;

import java.util.LinkedHashMap;
import java.util.Map;

import com.mojang.blaze3d.platform.InputConstants;
import dev.nimbus.gui.ClickGuiScreen;
import dev.nimbus.module.Module;
import dev.nimbus.module.ModuleManager;
import dev.nimbus.render.ButterflyKnifeAnimator;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

/** Reuses the vanilla/Fabric Controls bindings and options.txt for persistence. */
public final class Keybinds {
    private static KeyMapping menu;
    private static KeyMapping inspectKnife;
    private static final Map<Module, KeyMapping> toggles = new LinkedHashMap<>();
    private static boolean skipMenuOnce;

    private Keybinds() {}

    public static void init() {
        KeyMapping.Category category = KeyMapping.Category.register(
                Identifier.fromNamespaceAndPath(NimbusClient.MOD_ID, "main"));
        menu = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "key.nimbus.open_gui", InputConstants.Type.KEYSYM, InputConstants.KEY_RSHIFT, category));
        inspectKnife = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "key.nimbus.inspect_knife", InputConstants.Type.KEYSYM, InputConstants.KEY_V, category));
        for (Module m : ModuleManager.getAll()) {
            toggles.put(m, KeyBindingHelper.registerKeyBinding(new KeyMapping(
                    "key.nimbus.toggle." + m.id, InputConstants.Type.KEYSYM, InputConstants.UNKNOWN.getValue(), category)));
        }
    }

    public static void tick(Minecraft mc) {
        // held-key abilities
        ModuleManager.get("freecam").setEnabled(freecam().isDown());
        ModuleManager.get("zoom").setEnabled(zoom().isDown());

        while (menu.consumeClick()) {
            if (skipMenuOnce) {
                // Consume the spurious RSHIFT click GLFW emits when the user exits the GUI.
                skipMenuOnce = false;
                continue;
            }
            if (mc.screen instanceof ClickGuiScreen) {
                mc.setScreen(null);
            } else if (mc.screen == null) {
                mc.setScreen(new ClickGuiScreen(null));
            }
        }

        for (Map.Entry<Module, KeyMapping> e : toggles.entrySet()) {
            while (e.getValue().consumeClick()) {
                e.getKey().toggle();
                notifyToggle(mc, e.getKey());
            }
        }

        while (inspectKnife.consumeClick()) {
            ButterflyKnifeAnimator.triggerInspect();
        }
    }

    /** Pressed-state checks so the GUI can capture/rebind when options.txt unbinds a key (GLFW key == UNKNOWN). */
    public static void handleGuiKey(ClickGuiScreen gui, KeyEvent event) {
        if (event == null) return;
        if (matches(menu, event)) {
            // Swallow the GUI-close RSHIFT press so it doesn't reopen the menu on the next tick.
            skipMenuOnce = true;
            gui.onClose();
            return;
        }
        if (matches(inspectKnife, event)) {
            // ignore in GUI
            return;
        }
        for (Map.Entry<Module, KeyMapping> e : toggles.entrySet()) {
            if (matches(e.getValue(), event)) {
                e.getKey().toggle();
                notifyToggle(Minecraft.getInstance(), e.getKey());
            }
        }
    }

    private static boolean matches(KeyMapping mapping, KeyEvent event) {
        return mapping != null && mapping.matches(event);
    }

    private static void notifyToggle(Minecraft mc, Module m) {
        if (mc.player == null) return;
        mc.player.displayClientMessage(Component.literal("[" + NimbusClient.NAME + "] " + m.name + ": " + (m.isEnabled() ? "ON" : "OFF")), true);
    }

    public static KeyMapping menu() { return menu; }
    public static KeyMapping inspectKnife() { return inspectKnife; }
    public static KeyMapping toggle(Module m) { return toggles.get(m); }
    public static KeyMapping freecam() { return toggle(ModuleManager.get("freecam")); }
    public static KeyMapping zoom() { return toggle(ModuleManager.get("zoom")); }
}
