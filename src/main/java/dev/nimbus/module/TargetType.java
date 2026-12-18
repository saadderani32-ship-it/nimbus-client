package dev.nimbus.module;

import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.DispenserBlockEntity;
import net.minecraft.world.level.block.entity.DropperBlockEntity;
import net.minecraft.world.level.block.entity.EnderChestBlockEntity;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.level.block.entity.ShulkerBoxBlockEntity;
import net.minecraft.world.level.block.entity.SpawnerBlockEntity;
import net.minecraft.world.level.block.entity.TrappedChestBlockEntity;
import net.minecraft.world.level.block.entity.TrialSpawnerBlockEntity;

/** Everything the finder modules know how to highlight. */
public enum TargetType {
    CHEST("Chests", 0xFFAA00, true),
    TRAPPED_CHEST("Trapped Chests", 0xFF4040, true),
    ENDER_CHEST("Ender Chests", 0xAA44FF, false),
    BARREL("Barrels", 0x8B5A2B, true),
    SHULKER("Shulker Boxes", 0xFF77CC, true),
    DROPPER("Droppers", 0x44DDFF, true),
    DISPENSER("Dispensers", 0x6699FF, false),
    HOPPER("Hoppers", 0xAAAAAA, false),
    SPAWNER("Spawners", 0x33FF77, true),
    TRIAL_SPAWNER("Trial Spawners", 0xFFE14D, true);

    public final String label;
    public final int defaultColor;
    public final boolean defaultOn;

    TargetType(String label, int defaultColor, boolean defaultOn) {
        this.label = label;
        this.defaultColor = defaultColor;
        this.defaultOn = defaultOn;
    }

    /** Subclasses are checked before their parents (trapped chest before chest, dropper before dispenser). */
    public static TargetType of(BlockEntity be) {
        if (be instanceof TrappedChestBlockEntity) return TRAPPED_CHEST;
        if (be instanceof ChestBlockEntity) return CHEST;
        if (be instanceof EnderChestBlockEntity) return ENDER_CHEST;
        if (be instanceof BarrelBlockEntity) return BARREL;
        if (be instanceof ShulkerBoxBlockEntity) return SHULKER;
        if (be instanceof DropperBlockEntity) return DROPPER;
        if (be instanceof DispenserBlockEntity) return DISPENSER;
        if (be instanceof HopperBlockEntity) return HOPPER;
        if (be instanceof SpawnerBlockEntity) return SPAWNER;
        if (be instanceof TrialSpawnerBlockEntity) return TRIAL_SPAWNER;
        return null;
    }
}

