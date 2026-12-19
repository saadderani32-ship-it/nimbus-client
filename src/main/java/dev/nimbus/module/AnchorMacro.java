package dev.nimbus.module;

import dev.nimbus.setting.BoolSetting;
import dev.nimbus.setting.NumberSetting;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RespawnAnchorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Anchor macro: after you place a respawn anchor, auto-switch to glowstone,
 * right-click the anchor to charge it, then switch to a totem.
 *
 * Runs client-side by switching hotbar slots and sending a block-use interaction.
 * Use only where allowed.
 */
public final class AnchorMacro extends Module {
    public static AnchorMacro INSTANCE;

    public final BoolSetting autoTotem;
    public final BoolSetting onlyWhenAnchorHeld;
    public final NumberSetting actionDelay;
    public final NumberSetting anchorSlot;
    public final NumberSetting glowstoneSlot;
    public final NumberSetting totemSlot;

    private enum Stage { IDLE, SWITCH_GLOWSTONE, CLICK_GLOWSTONE, SWITCH_TOTEM }
    private Stage stage = Stage.IDLE;
    private BlockPos targetAnchorPos = null;
    private Direction targetFace = Direction.UP;
    private Vec3 targetHitVec = null;
    private int ticks = 0;
    private int prevSlot = -1;
    private int attempts = 0;

    public AnchorMacro() {
        super("Anchor Macro", "After placing a respawn anchor: switch to glowstone, charge it, then switch to totem.", Category.COMBAT);
        INSTANCE = this;
        group("Slots (1-9)");
        anchorSlot = add(new NumberSetting("Anchor Slot", 1, 1, 9, 1, ""));
        glowstoneSlot = add(new NumberSetting("Glowstone Slot", 2, 1, 9, 1, ""));
        totemSlot = add(new NumberSetting("Totem Slot", 3, 1, 9, 1, ""));
        group("Macro");
        onlyWhenAnchorHeld = add(new BoolSetting("Only When Anchor Held", true));
        autoTotem = add(new BoolSetting("Switch To Totem", true));
        actionDelay = add(new NumberSetting("Action Delay", 1, 0, 5, 1, " ticks"));
    }

    @Override
    public void onDisable() {
        reset();
    }

    private void reset() {
        stage = Stage.IDLE;
        targetAnchorPos = null;
        targetHitVec = null;
        targetFace = Direction.UP;
        ticks = 0;
        prevSlot = -1;
        attempts = 0;
    }

    private static boolean isAnchor(ItemStack stack) {
        return stack != null && stack.is(Items.RESPAWN_ANCHOR);
    }

    private static int slotIndex(NumberSetting s) {
        int v = s.getInt() - 1;
        if (v < 0) v = 0;
        if (v > 8) v = 8;
        return v;
    }

    private static void selectSlot(Minecraft mc, int slot) {
        if (mc.player == null) return;
        if (slot < 0 || slot > 8) return;
        mc.player.getInventory().setSelectedSlot(slot);
        try {
            if (mc.gameMode != null) mc.gameMode.ensureHasSentCarriedItem();
        } catch (Throwable ignored) {
            // method name may differ; slot is still selected client-side
        }
    }

    private static ItemStack slotStack(Minecraft mc, int slot) {
        if (mc.player == null) return ItemStack.EMPTY;
        return mc.player.getInventory().getItem(slot);
    }

    private static void useOnAnchor(Minecraft mc, BlockPos anchorPos, Direction face, Vec3 hitVec) {
        if (mc.gameMode == null || mc.player == null || mc.level == null) return;
        if (anchorPos == null) return;
        BlockHitResult hit = new BlockHitResult(
                hitVec != null ? hitVec : Vec3.atCenterOf(anchorPos),
                face != null ? face : Direction.UP,
                anchorPos,
                false
        );
        try {
            InteractionHand hand = InteractionHand.MAIN_HAND;
            // Use on the anchor block (charges it when holding glowstone).
            mc.gameMode.useItemOn(mc.player, hand, hit);
            try { mc.player.swing(hand); } catch (Throwable ignored) {}
        } catch (Throwable ignored) {
            // Fallback: generic use
            try {
                mc.gameMode.useItem(mc.player, InteractionHand.MAIN_HAND);
                try { mc.player.swing(InteractionHand.MAIN_HAND); } catch (Throwable ignored2) {}
            } catch (Throwable ignored2) {}
        }
    }

    /** Called by mixin when a block use succeeds on client. */
    public void onBlockUsed(Minecraft mc, BlockHitResult hit) {
        if (!isEnabled() || mc.player == null || mc.level == null || hit == null) return;
        if (stage != Stage.IDLE) return;
        if (hit.getType() != HitResult.Type.BLOCK) return;

        ItemStack hand = mc.player.getMainHandItem();
        boolean holdingAnchor = isAnchor(hand) || mc.player.getInventory().getSelectedSlot() == slotIndex(anchorSlot);
        if (onlyWhenAnchorHeld.get() && !holdingAnchor) return;

        BlockPos hitPos = hit.getBlockPos();
        BlockPos placePos = hitPos.relative(hit.getDirection());
        BlockPos anchorPos = null;

        if (mc.level.getBlockState(hitPos).is(Blocks.RESPAWN_ANCHOR)) {
            anchorPos = hitPos;
        } else if (mc.level.getBlockState(placePos).is(Blocks.RESPAWN_ANCHOR)) {
            anchorPos = placePos;
        } else if (holdingAnchor) {
            // Placement can be slightly offset in some cases; check common neighbors.
            // Fallback: assume placed at placePos.
            anchorPos = placePos;
        } else {
            return;
        }

        BlockState state = mc.level.getBlockState(anchorPos);
        if (state.is(Blocks.RESPAWN_ANCHOR)) {
            try {
                int charges = state.getValue(RespawnAnchorBlock.CHARGE);
                if (charges >= 4) return;
            } catch (Throwable ignored) {}
        }

        // Make sure configured glowstone slot actually has glowstone (safety hint, but still try).
        ItemStack glow = slotStack(mc, slotIndex(glowstoneSlot));
        if (glow.isEmpty() || !glow.is(Items.GLOWSTONE)) {
            // allow if user mislabeled but still try to proceed
        }

        targetAnchorPos = anchorPos.immutable();
        targetFace = hit.getDirection();
        targetHitVec = hit.getLocation();
        prevSlot = mc.player.getInventory().getSelectedSlot();
        stage = Stage.SWITCH_GLOWSTONE;
        ticks = actionDelay.getInt();
        attempts = 0;
    }

    @Override
    public void onTick(Minecraft mc) {
        if (mc.player == null || mc.level == null || mc.gameMode == null) {
            reset();
            return;
        }
        if (stage == Stage.IDLE) return;
        if (ticks > 0) {
            ticks--;
            return;
        }
        if (targetAnchorPos == null) { reset(); return; }

        BlockState state = mc.level.getBlockState(targetAnchorPos);
        if (!state.is(Blocks.RESPAWN_ANCHOR)) {
            // If anchor hasn't appeared yet (placement delay), wait a bit.
            if (stage == Stage.SWITCH_GLOWSTONE) {
                ticks = 1;
                return;
            }
            reset();
            return;
        }

        int charges = 0;
        try { charges = state.getValue(RespawnAnchorBlock.CHARGE); } catch (Throwable ignored) {}

        switch (stage) {
            case SWITCH_GLOWSTONE -> {
                if (charges >= 4) {
                    stage = autoTotem.get() ? Stage.SWITCH_TOTEM : Stage.IDLE;
                    ticks = actionDelay.getInt();
                    if (stage == Stage.IDLE) reset();
                    return;
                }
                selectSlot(mc, slotIndex(glowstoneSlot));
                stage = Stage.CLICK_GLOWSTONE;
                ticks = Math.max(0, actionDelay.getInt());
            }
            case CLICK_GLOWSTONE -> {
                if (charges >= 4) {
                    stage = autoTotem.get() ? Stage.SWITCH_TOTEM : Stage.IDLE;
                    ticks = actionDelay.getInt();
                    if (stage == Stage.IDLE) reset();
                    return;
                }
                // Ensure glowstone slot selected before clicking.
                selectSlot(mc, slotIndex(glowstoneSlot));
                useOnAnchor(mc, targetAnchorPos, targetFace, targetHitVec);
                attempts++;
                if (charges < 4 && attempts < 3) {
                    // retry next tick in case of timing/server lag
                    ticks = Math.max(1, actionDelay.getInt());
                    return;
                }
                stage = autoTotem.get() ? Stage.SWITCH_TOTEM : Stage.IDLE;
                ticks = Math.max(1, actionDelay.getInt() + 1);
                if (stage == Stage.IDLE) reset();
            }
            case SWITCH_TOTEM -> {
                selectSlot(mc, slotIndex(totemSlot));
                reset();
            }
            default -> reset();
        }
    }
}
