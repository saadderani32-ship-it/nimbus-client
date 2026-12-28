package dev.nimbus.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.nimbus.render.ButterflyKnifeAnimator;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

public final class ButterflyKnifeRenderer {
    private ButterflyKnifeRenderer() {}

    public static boolean isSword(ItemStack stack) {
        return ButterflyKnifeAnimator.isButterflySword(stack);
    }

    public static Identifier bladeTex(ItemStack stack) {
        return Identifier.fromNamespaceAndPath("nimbus", "textures/item/" + material(stack) + "_blade.png");
    }
    public static Identifier handleTex(ItemStack stack) {
        return Identifier.fromNamespaceAndPath("nimbus", "textures/item/" + material(stack) + "_handle.png");
    }

    private static String material(ItemStack stack) {
        if (stack.is(Items.WOODEN_SWORD)) return "wooden";
        if (stack.is(Items.STONE_SWORD)) return "stone";
        if (stack.is(Items.IRON_SWORD)) return "iron";
        if (stack.is(Items.GOLDEN_SWORD)) return "golden";
        if (stack.is(Items.DIAMOND_SWORD)) return "diamond";
        if (stack.is(Items.NETHERITE_SWORD)) return "netherite";
        return "iron";
    }

    /**
     * Render a balisong in first person. poseStack is already positioned/oriented for the hand item.
     * Coordinates are in item model units where 16 units = 1 block, centered like vanilla item models.
     */
    public static void renderFirstPerson(PoseStack poseStack, SubmitNodeCollector buffer, int packedLight, ItemStack stack, boolean leftHand) {
        poseStack.pushPose();

        // Base placement to match hand-held feel
        poseStack.translate(0.0f, 0.0f, 0.0f);
        // Apply whole-knife animation offsets
        poseStack.translate(ButterflyKnifeAnimator.knifePosX * (leftHand ? -1 : 1), ButterflyKnifeAnimator.knifePosY, ButterflyKnifeAnimator.knifePosZ);
        poseStack.mulPose(Axis.YP.rotationDegrees(ButterflyKnifeAnimator.knifeRotY * (leftHand ? -1 : 1)));
        poseStack.mulPose(Axis.ZP.rotationDegrees(ButterflyKnifeAnimator.knifeRotZ * (leftHand ? -1 : 1)));

        // Convert model units (0..16) to world-ish local space used by hand renderer (-0.5..0.5)
        poseStack.translate(-0.5f, -0.5f, -0.5f);
        float s = 1f / 16f;
        poseStack.scale(s, s, s);

        // Pivot point in model units
        float px = 8f, py = 6f, pz = 8f;

        // Render handles (they rotate around pivot)
        // Handle A
        poseStack.pushPose();
        poseStack.translate(px, py, pz);
        poseStack.mulPose(Axis.ZP.rotationDegrees(ButterflyKnifeAnimator.handleA * (leftHand ? -1 : 1)));
        poseStack.translate(-px, -py, -pz);
        drawHandle(poseStack, buffer, packedLight, stack, true);
        poseStack.popPose();

        // Handle B
        poseStack.pushPose();
        poseStack.translate(px, py, pz);
        poseStack.mulPose(Axis.ZP.rotationDegrees(-ButterflyKnifeAnimator.handleB * (leftHand ? -1 : 1)));
        poseStack.translate(-px, -py, -pz);
        drawHandle(poseStack, buffer, packedLight, stack, false);
        poseStack.popPose();

        // Blade (small flourish rotation possible)
        poseStack.pushPose();
        poseStack.translate(px, py, pz);
        poseStack.mulPose(Axis.ZP.rotationDegrees(ButterflyKnifeAnimator.blade * (leftHand ? -1 : 1)));
        poseStack.translate(-px, -py, -pz);
        drawBlade(poseStack, buffer, packedLight, stack);
        poseStack.popPose();

        poseStack.popPose();
    }

    private static void drawBlade(PoseStack poseStack, SubmitNodeCollector buffer, int light, ItemStack stack) {
        Identifier tex = bladeTex(stack);
        buffer.submitCustomGeometry(poseStack, RenderTypes.entityCutoutNoCull(tex), (pose, vc) -> {
            // tang
            box(vc, pose, 7.6f,5.0f,7.8f, 8.4f,7.2f,8.2f, light, 0.35f,0.35f,0.35f,1f);
            // blade body
            box(vc, pose, 7.75f,7.2f,7.85f, 8.25f,13.8f,8.15f, light, 0.95f,0.95f,0.95f,1f);
            // spine
            box(vc, pose, 8.2f,7.2f,7.86f, 8.45f,13.5f,8.14f, light, 0.75f,0.75f,0.78f,1f);
            // edge bevel
            box(vc, pose, 7.45f,7.2f,7.9f, 7.75f,13.2f,8.1f, light, 1.0f,1.0f,1.0f,1f);
            // tip
            box(vc, pose, 7.8f,13.8f,7.88f, 8.2f,15.2f,8.12f, light, 0.98f,0.98f,0.98f,1f);
            // tip edge
            box(vc, pose, 7.55f,13.6f,7.92f, 7.8f,14.8f,8.08f, light, 1f,1f,1f,1f);
            // pivot ring
            box(vc, pose, 7.45f,5.8f,7.65f, 8.55f,6.6f,8.35f, light, 0.7f,0.7f,0.72f,1f);
        });
    }

    private static void drawHandle(PoseStack poseStack, SubmitNodeCollector buffer, int light, ItemStack stack, boolean a) {
        Identifier tex = handleTex(stack);
        buffer.submitCustomGeometry(poseStack, RenderTypes.entityCutoutNoCull(tex), (pose, vc) -> {
            float zOff = a ? -0.45f : 0.45f;
            float z1 = 7.55f + zOff;
            float z2 = 8.05f + zOff;
            // main handle
            box(vc, pose, 7.35f,0.2f,z1, 8.65f,5.9f,z2, light, 0.9f,0.9f,0.9f,1f);
            // inner liner
            box(vc, pose, 7.45f,0.4f, a ? z2 : (z1-0.1f), 8.55f,5.7f, a ? (z2+0.1f) : z1, light, 0.6f,0.6f,0.62f,1f);
            // end cap
            box(vc, pose, 7.25f,-0.1f,z1-0.05f, 8.75f,0.4f,z2+0.05f, light, 0.75f,0.75f,0.78f,1f);
            // pivot end
            box(vc, pose, 7.25f,5.7f,z1-0.05f, 8.75f,6.1f,z2+0.05f, light, 0.75f,0.75f,0.78f,1f);
            // latch pin
            box(vc, pose, 7.1f,5.75f,7.85f, 8.9f,6.05f,8.15f, light, 0.8f,0.8f,0.82f,1f);
            // grip slots
            for (int i=0;i<4;i++) {
                float gy = 1.2f + i*1.2f;
                box(vc, pose, 7.5f,gy,z1-0.02f, 8.5f,gy+0.4f,z2+0.02f, light, 0.45f,0.45f,0.48f,1f);
            }
            // little screws/pins
            box(vc, pose, 7.9f,0.6f,z1-0.03f, 8.1f,0.8f,z2+0.03f, light, 0.85f,0.82f,0.7f,1f);
            box(vc, pose, 7.9f,5.2f,z1-0.03f, 8.1f,5.4f,z2+0.03f, light, 0.85f,0.82f,0.7f,1f);
        });
    }

    // Draw a colored box in model units (0..16). Uses vertex color white-ish but texture provides material; we'll sample full texture via simple UVs.
    private static void box(com.mojang.blaze3d.vertex.VertexConsumer vc, PoseStack.Pose pose,
                            float x1,float y1,float z1,float x2,float y2,float z2,
                            int light, float r,float g,float b,float a) {
        Matrix4f mat = pose.pose();
        Matrix3f nmat = pose.normal();
        // map 0..16 to 0..1 UV
        float u1 = 0f, v1 = 0f, u2 = 1f, v2 = 1f;
        // down (y1)
        quad(vc, mat, nmat, x1,y1,z2, x2,y1,z2, x2,y1,z1, x1,y1,z1, 0,-1,0, u1,v1,u2,v2, r,g,b,a, light);
        // up (y2)
        quad(vc, mat, nmat, x1,y2,z1, x2,y2,z1, x2,y2,z2, x1,y2,z2, 0,1,0, u1,v1,u2,v2, r,g,b,a, light);
        // north (z1)
        quad(vc, mat, nmat, x2,y1,z1, x1,y1,z1, x1,y2,z1, x2,y2,z1, 0,0,-1, u1,v1,u2,v2, r,g,b,a, light);
        // south (z2)
        quad(vc, mat, nmat, x1,y1,z2, x2,y1,z2, x2,y2,z2, x1,y2,z2, 0,0,1, u1,v1,u2,v2, r,g,b,a, light);
        // west (x1)
        quad(vc, mat, nmat, x1,y1,z1, x1,y1,z2, x1,y2,z2, x1,y2,z1, -1,0,0, u1,v1,u2,v2, r,g,b,a, light);
        // east (x2)
        quad(vc, mat, nmat, x2,y1,z2, x2,y1,z1, x2,y2,z1, x2,y2,z2, 1,0,0, u1,v1,u2,v2, r,g,b,a, light);
    }

    private static void quad(com.mojang.blaze3d.vertex.VertexConsumer vc, Matrix4f mat, Matrix3f nmat,
                             float x1,float y1,float z1, float x2,float y2,float z2, float x3,float y3,float z3, float x4,float y4,float z4,
                             float nx,float ny,float nz,
                             float u1,float v1,float u2,float v2,
                             float r,float g,float b,float a, int light) {
        // 4 vertices
        v(vc, mat, nmat, x1,y1,z1, u1,v2, r,g,b,a, light, nx,ny,nz);
        v(vc, mat, nmat, x2,y2,z2, u2,v2, r,g,b,a, light, nx,ny,nz);
        v(vc, mat, nmat, x3,y3,z3, u2,v1, r,g,b,a, light, nx,ny,nz);
        v(vc, mat, nmat, x4,y4,z4, u1,v1, r,g,b,a, light, nx,ny,nz);
    }

    private static void v(com.mojang.blaze3d.vertex.VertexConsumer vc, Matrix4f mat, Matrix3f nmat,
                          float x,float y,float z, float u,float vv,
                          float r,float g,float b,float a, int light, float nx,float ny,float nz) {
        vc.addVertex(mat, x, y, z)
          .setColor(r,g,b,a)
          .setUv(u, vv)
          .setOverlay(OverlayTexture.NO_OVERLAY)
          .setLight(light)
          .setNormal(nx, ny, nz);
    }
}
