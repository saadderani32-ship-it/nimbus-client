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
        for (Module m : ModuleManager.all()) {
            if (m.toggleable) {
                toggles.put(m, KeyBindingHelper.registerKeyBinding(new KeyMapping(
                        "key.nimbus.toggle." + m.id(), InputConstants.Type.KEYSYM, -1, category)));
            }
        }
    }

    public static KeyMapping menu() { return menu; }
    public static KeyMapping inspectKnife() { return inspectKnife; }
    public static KeyMapping forModule(Module m) { return toggles.get(m); }
    public static String label(KeyMapping key) {
        if (key == null || key.isUnbound()) return "None";
        return key.getTranslatedKeyMessage().getString();
    }

    public static boolean isMenuKey(KeyEvent event) { return menu != null && menu.matches(event); }

    /** Returns an explanation if the key is already in use; otherwise saves the new mapping. */
    public static String assign(KeyMapping target, InputConstants.Key key) {
        Minecraft mc = Minecraft.getInstance();
        if (target == null) return "No binding selected";
        if (target == menu && key.equals(InputConstants.UNKNOWN)) return "Menu key cannot be empty";
        if (!key.equals(InputConstants.UNKNOWN)) {
            for (KeyMapping other : mc.options.keyMappings) {
                if (other != target && !other.isUnbound() && other.saveString().equals(key.getName())) {
                    return "In use: " + Component.translatable(other.getName()).getString();
                }
            }
        }
        target.setKey(key);
        KeyMapping.resetMapping();
        // Rebinding should not also perform the bound action.
        while (target.consumeClick()) {}
        target.setDown(false);
        mc.options.save();
        return null;
    }

    public static void suppressNextMenuClick() {
        skipMenuOnce = true;
        while (menu.consumeClick()) {}
    }

    public static void tick(Minecraft mc) {
        boolean skip = skipMenuOnce;
        skipMenuOnce = false;
        boolean open = false;
        while (menu.consumeClick()) open = true;
        boolean gameplay = mc.screen == null && mc.player != null;
        if (!skip && open && gameplay) {
            mc.setScreen(new ClickGuiScreen());
            gameplay = false;
        }
        while (inspectKnife.consumeClick()) {
            if (gameplay) ButterflyKnifeAnimator.triggerInspect();
        }
        for (var entry : toggles.entrySet()) {
            boolean pressed = false;
            while (entry.getValue().consumeClick()) pressed = true;
            if (pressed && gameplay) {
                Module module = entry.getKey();
                boolean previous = module.isEnabled();
                module.toggle();
                if (module.isEnabled() != previous) {
                    mc.player.displayClientMessage(Component.literal(
                            module.displayName() + ": " + (module.isEnabled() ? "ON" : "OFF")), true);
                    Config.save();
                }
            }
        }
    }
}
