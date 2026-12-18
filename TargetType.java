package dev.nimbus.module;

import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ShulkerBoxBlock;
import net.minecraft.world.level.block.state.BlockState;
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
    DISPENSER("Dispensers", 0x6699FF, true),
    LEVER("Levers", 0xF9E17C, true),
    PISTON("Pistons", 0xF5B86A, true),
    STICKY_PISTON("Sticky Pistons", 0x88DFA4, true),
    HOPPER("Hoppers", 0xAAAAAA, false),
    SPAWNER("Spawners", 0x33FF77, true),
    TRIAL_SPAWNER("Trial Spawners", 0xFFE14D, true),
    NETHER_PORTAL("Nether Portals", 0xA963FF, true),
    END_PORTAL("End Portals", 0x52E6D8, true),
    END_GATEWAY("End Gateways", 0x77B5FF, true);

    public final String label;
    public final int defaultColor;
    public final boolean defaultOn;

    TargetType(String label, int defaultColor, boolean defaultOn) {
        this.label = label;
        this.defaultColor = defaultColor;
        this.defaultOn = defaultOn;
    }

    /** Block-state recognition independent of whether the server sent a block entity. */
    public static TargetType ofScanBlock(BlockState state) {
        if (state.is(Blocks.TRAPPED_CHEST)) return TRAPPED_CHEST;
        if (state.is(Blocks.CHEST)) return CHEST;
        if (state.is(Blocks.ENDER_CHEST)) return ENDER_CHEST;
        if (state.is(Blocks.BARREL)) return BARREL;
        if (state.getBlock() instanceof ShulkerBoxBlock) return SHULKER;
        if (state.is(Blocks.HOPPER)) return HOPPER;
        if (state.is(Blocks.SPAWNER)) return SPAWNER;
        if (state.is(Blocks.TRIAL_SPAWNER)) return TRIAL_SPAWNER;
        if (state.is(Blocks.DROPPER)) return DROPPER;
        if (state.is(Blocks.DISPENSER)) return DISPENSER;
        if (state.is(Blocks.LEVER)) return LEVER;
        if (state.is(Blocks.PISTON)) return PISTON;
        if (state.is(Blocks.STICKY_PISTON)) return STICKY_PISTON;
        if (state.is(Blocks.NETHER_PORTAL)) return NETHER_PORTAL;
        if (state.is(Blocks.END_PORTAL)) return END_PORTAL;
        if (state.is(Blocks.END_GATEWAY)) return END_GATEWAY;
        return null;
    }

    public boolean usesBlockScan() {
        return true;
    }

    public boolean isStorage(){
        return switch(this){
            case CHEST,TRAPPED_CHEST,ENDER_CHEST,BARREL,SHULKER,DROPPER,DISPENSER,HOPPER -> true;
            default -> false;
        };
    }
    public static boolean isStorageBlock(BlockState state){
        TargetType t=ofScanBlock(state);
        return t!=null&&t.isStorage();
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

