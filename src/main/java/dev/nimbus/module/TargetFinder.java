package dev.nimbus.module;

/** A narrowly configured finder with its own hotkey, colors and display settings. */
public final class TargetFinder extends FinderModule {
    public TargetFinder(String name,String description,TargetType... types) {
        super(name,description,types);
        for(var setting:typeToggle.values()) if(!setting.get())setting.toggle();
    }
}
