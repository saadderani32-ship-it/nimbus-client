package dev.nimbus.module;
import dev.nimbus.Config;
import dev.nimbus.setting.ModeSetting;
public final class ConfigManager extends Module {
    public final ModeSetting slot;
    public String status="Presets store module settings, not hotkeys.";
    public ConfigManager(){
        super("Config Manager","Save or load one of three local settings presets.",Category.SETTINGS);
        toggleable=false;enabled=true;
        slot=add(new ModeSetting("Preset Slot","Preset 1","Preset 1","Preset 2","Preset 3"));
    }
    public void saveSelected(){status=Config.savePreset(slot.getIndex());}
    public void loadSelected(){
        int i=slot.getIndex();status=Config.loadPreset(i);slot.setIndex(i);
    }
}
