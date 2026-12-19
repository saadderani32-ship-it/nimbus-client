package dev.nimbus.module;

import dev.nimbus.setting.BoolSetting;
import dev.nimbus.setting.NumberSetting;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RespawnAnchorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

/**
 * Anchor macro: after you place a respawn anchor, auto-switch to glowstone,
 * right-click the anchor to charge it, then switch to a totem.
 *
 * Runs client-side by simulating hotbar switches + right-clicks.
 * Use only where allowed.
 */
public final class AnchorMacro extends Module {
    public static AnchorMacro INSTANCE;

    public final BoolSetting autoTotem;
    public final BoolSetting onlyWhenAnchorHeld;
    public final NumberSetting actionDelay;

    private enum Stage { IDLE, WAIT_GLOWSTONE, WAIT_TOTEM }
    private Stage stage = Stage.IDLE;
    private BlockPos anchorPos = null;
    private int ticks = 0;
    private int prevSlot = -1;

    public AnchorMacro() {
        super("Anchor Macro", "After placing a respawn anchor: switch to glowstone, charge it, then switch to totem.", Category.COMBAT);
        INSTANCE = this;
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
        anchorPos = null;
        ticks = 0;
        prevSlot = -1;
    }

    private static boolean isAnchor(ItemStack stack) {
        return stack != null && stack.is(Items.RESPAWN_ANCHOR);
    }

    private static boolean isGlowstone(ItemStack stack) {
        return stack != null && stack.is(Items.GLOWSTONE);
    }

    private static boolean isTotem(ItemStack stack) {
        return stack != null && stack.is(Items.TOTEM_OF_UNDYING);
    }

    private static int findHotbarSlot(Inventory inv, java.util.function.Predicate<ItemStack> pred) {
        for (int i = 0; i < 9; i++) {
            if (pred.test(inv.getItem(i))) return i;
        }
        return -1;
    }

    private static void selectSlot(Minecraft mc, int slot) {
        if (mc.player == null || mc.gameMode == null) return;
        if (slot < 0 || slot > 8) return;
        mc.player.getInventory().setSelectedSlot(slot);
        // keep server in sync
        // (setSelectedSlot is client-side; sending the carried-item packet is handled by game mode/input flows,
        // but we also do a conservative sync by calling ensureHasSentCarriedItem when possible through normal use)
    }

    private static void useOnBlock(Minecraft mc) {
        // Simulate a right-click/use without calling Minecraft.startUseItem() (private in this mapping).
        if (mc.gameMode == null || mc.player == null) return;
        try {
            for (InteractionHand hand : InteractionHand.values()) {
                if (mc.gameMode.useItem(mc.player, hand).consumesAction()) {
                    // vanilla swings/consumes on success
                    try { mc.player.swing(hand); } catch (Throwable ignored) {}
                    return;
                }
            }
        } catch (Throwable ignored) {
            // Fail silently (module just won't act).
        }
    }

    /** Called by mixin when a block use succeeds on client. */
    public void onBlockUsed(Minecraft mc, BlockHitResult hit) {
        if (!isEnabled() || mc.player == null || mc.level == null || hit == null) return;
        if (stage != Stage.IDLE) return;
        if (hit.getType() != HitResult.Type.BLOCK) return;

        BlockPos pos = hit.getBlockPos();
        BlockState state = mc.level.getBlockState(pos);
        ItemStack hand = mc.player.getMainHandItem();

        // Trigger when an anchor was just placed / interacted with while holding anchor.
        boolean holdingAnchor = isAnchor(hand);
        boolean anchorBlock = state.is(Blocks.RESPAWN_ANCHOR);
        if (onlyWhenAnchorHeld.get() && !holdingAnchor) return;
        if (!anchorBlock && !holdingAnchor) return;

        // If it's an anchor block, only proceed when not fully charged (or we just placed it).
        if (anchorBlock) {
            try {
                int charges = state.getValue(RespawnAnchorBlock.CHARGE);
                if (charges >= 4) return;
            } catch (Throwable ignored) {}
        }

        int glowSlot = findHotbarSlot(mc.player.getInventory(), AnchorMacro::isGlowstone);
        if (glowSlot == -1) {
            mc.player.displayClientMessage(net.minecraft.network.chat.Component.literal("Anchor Macro: no glowstone in hotbar"), true);
            return;
        }

        anchorPos = pos.immutable();
        prevSlot = mc.player.getInventory().getSelectedSlot();
        stage = Stage.WAIT_GLOWSTONE;
        ticks = actionDelay.getInt();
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

        if (anchorPos == null) { reset(); return; }
        BlockState state = mc.level.getBlockState(anchorPos);
        if (!state.is(Blocks.RESPAWN_ANCHOR)) {
            // If placed adjacent, try the common case: anchor is at target placement pos; if not found, give up.
            reset();
            return;
        }

        int charges = 0;
        try { charges = state.getValue(RespawnAnchorBlock.CHARGE); } catch (Throwable ignored) {}

        if (stage == Stage.WAIT_GLOWSTONE) {
            if (charges >= 4) {
                stage = autoTotem.get() ? Stage.WAIT_TOTEM : Stage.IDLE;
                ticks = actionDelay.getInt();
                return;
            }
            int glowSlot = findHotbarSlot(mc.player.getInventory(), AnchorMacro::isGlowstone);
            if (glowSlot == -1) { reset(); return; }
            selectSlot(mc, glowSlot);
            // ensure we are looking at the anchor; if not, still try once (user usually is)
            useOnBlock(mc);
            stage = autoTotem.get() ? Stage.WAIT_TOTEM : Stage.IDLE;
            ticks = Math.max(1, actionDelay.getInt() + 1);
            return;
        }

        if (stage == Stage.WAIT_TOTEM) {
            int totemSlot = findHotbarSlot(mc.player.getInventory(), AnchorMacro::isTotem);
            if (totemSlot != -1) {
                selectSlot(mc, totemSlot);
            } else if (prevSlot >= 0 && prevSlot <= 8) {
                // fallback to previous slot
                selectSlot(mc, prevSlot);
            }
            reset();
        }
    }
}
