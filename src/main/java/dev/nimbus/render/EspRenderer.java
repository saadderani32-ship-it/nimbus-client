package dev.nimbus.render;

import org.joml.Matrix4f;

import com.mojang.blaze3d.vertex.PoseStack;

import dev.nimbus.module.FinderModule;
import dev.nimbus.module.ModuleManager;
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
            if (m.isEnabled()) {
                any = true;
                break;
            }
        }
        if (!any && !dev.nimbus.module.SusChunkFinder.INSTANCE.isEnabled()) {
            return;
        }

        PoseStack matrices = context.matrices();
        Vec3 cam = context.worldState().cameraRenderState.pos;

        float partial = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        Entity viewer = mc.getCameraEntity() != null ? mc.getCameraEntity() : mc.player;
        Vec3 look = viewer.getViewVector(partial);
        Vec3 feet = viewer.getPosition(partial);

        matrices.pushPose();
        DEPTH.beginFrame(cam);
        WALLS.beginFrame(cam);
        Matrix4f pose = matrices.last().pose();

        for (FinderModule m : ModuleManager.finders()) {
            if (m.isEnabled()) {
                m.render(DEPTH, WALLS, pose, cam, look, feet);
            }
        }

        if (dev.nimbus.module.SusChunkFinder.INSTANCE.isEnabled()) {
            dev.nimbus.module.SusChunkFinder.INSTANCE.render(DEPTH, WALLS, pose, cam);
        }
        matrices.popPose();

        DEPTH.flush(mc);
        WALLS.flush(mc);
    }
}

