package dev.nimbus.module;

/** Highlights chests, shulker boxes, droppers and other storage block entities. */
public class StorageFinder extends FinderModule {
    @Override public String displayName() { return "Storage ESP"; }
    public StorageFinder() {
        super("Storage Finder",
                "Block ESP: storage, droppers, dispensers, levers, pistons and more.",
                TargetType.CHEST,
                TargetType.TRAPPED_CHEST,
                TargetType.ENDER_CHEST,
                TargetType.BARREL,
                TargetType.SHULKER,
                TargetType.DROPPER,
                TargetType.DISPENSER,
                TargetType.LEVER,
                TargetType.PISTON,
                TargetType.STICKY_PISTON,
                TargetType.HOPPER);
    }
}

