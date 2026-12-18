package dev.nimbus.render;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;

import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;

/**
 * Two translucent filled-quad pipelines: one depth tested (normal) and one that ignores depth
 * so highlights show through walls. Both are built from vanilla's debug filled-box snippet.
 */
public final class Pipelines {
    public static final RenderPipeline DEPTH = RenderPipelines.register(
            RenderPipeline.builder(RenderPipelines.DEBUG_FILLED_SNIPPET)
                    .withLocation(Identifier.fromNamespaceAndPath("nimbus", "pipeline/esp_depth"))
                    .withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
                    .withCull(false)
                    .withDepthWrite(false)
                    .build());

    public static final RenderPipeline WALLS = RenderPipelines.register(
            RenderPipeline.builder(RenderPipelines.DEBUG_FILLED_SNIPPET)
                    .withLocation(Identifier.fromNamespaceAndPath("nimbus", "pipeline/esp_walls"))
                    .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
                    .withCull(false)
                    .withDepthWrite(false)
                    .build());

    private Pipelines() {
    }

    /** Touching this class registers the pipelines; call once during client init. */
    public static void init() {
    }
}

