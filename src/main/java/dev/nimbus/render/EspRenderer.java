package dev.nimbus.render;

import org.joml.Matrix4f;

import com.mojang.blaze3d.vertex.PoseStack;

import dev.nimbus.module.FinderModule;
import dev.nimbus.module.EntityVisuals;
import dev.nimbus.module.ModuleManager;
import dev.nimbus.module.PlayerEsp;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/** Hooks the world render event and lets every enabled finder module draw into two shared batches. */
public final class EspRenderer {
    private static final Batch DEPTH = new Batch("depth", Pipelines.DEPTH);
    private static final Batch WALLS = new Batch("walls", Pipelines.WALLS);

    private EspRenderer() {
    }

    public static void init() {
        Pipelines.init();
        WorldRenderEvents.BEFORE_TRANSLUCENT.register(EspRenderer::onRender);
        ClientLifecycleEvents.CLIENT_STOPPING.register(client -> {
            DEPTH.close();
            WALLS.close();
        });
    }

    private static void onRender(WorldRenderContext context) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) {
            return;
        }

        boolean any = false;
        for (FinderModule m : ModuleManager.finders()) {
            if (m.isActive(mc)) {
                any = true;
                break;
            }
        }
        boolean extra = ModuleManager.all().stream().anyMatch(m->m instanceof EntityVisuals e && !e.isLabel() && e.isActive(mc));
        if (!any && !extra && !dev.nimbus.module.SusChunkFinder.INSTANCE.isActive(mc)
                && !dev.nimbus.module.StashFinder.INSTANCE.isActive(mc) && !PlayerEsp.INSTANCE.isActive(mc)
                && !dev.nimbus.module.HoleEsp.INSTANCE.isActive(mc) && !dev.nimbus.module.LightFinder.INSTANCE.isActive(mc)) {
            return;
        }

        PoseStack matrices = context.matrices();
        Vec3 cam = context.worldState().cameraRenderState.pos;

        float partial = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        Entity viewer = mc.getCameraEntity() != null ? mc.getCameraEntity() : mc.player;
        var cameraForward=mc.gameRenderer.getMainCamera().forwardVector();
        Vec3 look = new Vec3(cameraForward.x(),cameraForward.y(),cameraForward.z()).normalize();
        Vec3 feet = viewer.getPosition(partial);

        matrices.pushPose();
        DEPTH.beginFrame(cam);
        WALLS.beginFrame(cam);
        Matrix4f pose = matrices.last().pose();

        for (FinderModule m : ModuleManager.finders()) {
            if (m.isActive(mc)) {
                m.render(DEPTH, WALLS, pose, cam, look, feet);
            }
        }

        if (dev.nimbus.module.SusChunkFinder.INSTANCE.isActive(mc)) {
            dev.nimbus.module.SusChunkFinder.INSTANCE.render(DEPTH, WALLS, pose, cam);
        }
        if (dev.nimbus.module.StashFinder.INSTANCE.isActive(mc)) {
            dev.nimbus.module.StashFinder.INSTANCE.render(DEPTH, WALLS, pose, cam);
        }
        if (dev.nimbus.module.HoleEsp.INSTANCE.isActive(mc)) {
            dev.nimbus.module.HoleEsp.INSTANCE.render(DEPTH, WALLS, pose, cam);
        }
        if (dev.nimbus.module.LightFinder.INSTANCE.isActive(mc)) {
            dev.nimbus.module.LightFinder.INSTANCE.render(DEPTH, WALLS, pose, cam);
        }
        if(PlayerEsp.INSTANCE.isActive(mc))PlayerEsp.INSTANCE.render(mc,DEPTH,WALLS,pose,cam,look,feet,partial);
        for(var module:ModuleManager.all())if(module instanceof EntityVisuals e)e.render(mc,DEPTH,WALLS,pose,cam,look,partial);
        matrices.popPose();

        DEPTH.flush(mc);
        WALLS.flush(mc);
    }
}

