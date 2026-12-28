package dev.nimbus.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.nimbus.render.ButterflyKnifeAnimator;
import dev.nimbus.render.ButterflyKnifeRenderer;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemInHandRenderer.class)
public class ItemInHandRendererMixin {

    @Inject(method = "renderArmWithItem", at = @At("HEAD"), cancellable = true, require = 0)
    private void nimbus$renderButterflyKnife(AbstractClientPlayer player,
                                             float partialTick,
                                             float pitch,
                                             InteractionHand hand,
                                             float swingProgress,
                                             ItemStack stack,
                                             float equippedProgress,
                                             PoseStack poseStack,
                                             SubmitNodeCollector buffer,
                                             int packedLight,
                                             CallbackInfo ci) {
        if (stack == null || !ButterflyKnifeRenderer.isSword(stack)) return;
        if (player == null || !player.isScoping()) {
            // continue
        }
        // Only replace first-person hand rendering; let normal path handle empty/offhand edge cases.
        ci.cancel();

        boolean mainHand = hand == InteractionHand.MAIN_HAND;
        HumanoidArm arm = mainHand ? player.getMainArm() : player.getMainArm().getOpposite();
        boolean rightArm = arm == HumanoidArm.RIGHT;
        float side = rightArm ? 1.0F : -1.0F;

        poseStack.pushPose();

        // Base transform similar to vanilla held item but stable for our custom animation.
        // Apply equip/swing offset (vanilla-like) so it still feels attached to hand.
        float equip = equippedProgress;
        poseStack.translate(side * 0.48F, -0.48F + equip * -0.6F, -0.80F);

        // small vanilla-like swing influence (kept subtle; main motion is from animator)
        float swingSqrt = (float)Math.sqrt((double)swingProgress);
        float swingX = -0.4F * (float)Math.sin(swingSqrt * (float)Math.PI);
        float swingY = 0.2F * (float)Math.sin(swingSqrt * ((float)Math.PI * 2F));
        float swingZ = -0.2F * (float)Math.sin(swingProgress * (float)Math.PI);
        poseStack.translate(side * swingX, swingY, swingZ);

        // Orient into a comfortable first-person knife hold
        poseStack.translate(side * -0.05F, 0.05F, 0.0F);
        poseStack.mulPose(com.mojang.math.Axis.XP.rotationDegrees(-22.0F));
        poseStack.mulPose(com.mojang.math.Axis.YP.rotationDegrees(side * 18.0F));
        poseStack.mulPose(com.mojang.math.Axis.ZP.rotationDegrees(side * 29.0F));

        // Make model visible at a good size
        poseStack.scale(0.85F, 0.85F, 0.85F);

        ButterflyKnifeRenderer.renderFirstPerson(poseStack, buffer, packedLight, stack, !rightArm);

        poseStack.popPose();
    }
}
