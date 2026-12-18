package dev.nimbus.render;

import java.util.OptionalDouble;
import java.util.OptionalInt;

import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Vector3f;
import org.joml.Vector4f;
import org.lwjgl.system.MemoryUtil;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.VertexFormat;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MappableRingBuffer;
import net.minecraft.client.renderer.rendertype.RenderType;

/**
 * Collects quads for one pipeline during a frame and draws them in one call.
 * Everything here goes through the 1.21.11 blaze3d API.
 */
public final class Batch {
    private static final Vector4f COLOR_MODULATOR = new Vector4f(1f, 1f, 1f, 1f);
    private static final Vector3f MODEL_OFFSET = new Vector3f();
    private static final Matrix4f TEXTURE_MATRIX = new Matrix4f();

    private final String label;
    private final RenderPipeline pipeline;
    private final ByteBufferBuilder allocator = new ByteBufferBuilder(RenderType.SMALL_BUFFER_SIZE);
    private BufferBuilder buffer;
    private MappableRingBuffer vertexBuffer;
    private double originX,originY,originZ;
    public void beginFrame(net.minecraft.world.phys.Vec3 cam){originX=cam.x;originY=cam.y;originZ=cam.z;}

    public Batch(String label, RenderPipeline pipeline) {
        this.label = label;
        this.pipeline = pipeline;
    }

    private BufferBuilder buf() {
        if (buffer == null) {
            buffer = new BufferBuilder(allocator, pipeline.getVertexFormatMode(), pipeline.getVertexFormat());
        }
        return buffer;
    }

    /** Axis-aligned box, all six faces, in world-relative coordinates. */
    public void box(Matrix4fc m, double x0, double y0, double z0, double x1, double y1, double z1,
                    float r, float g, float b, float a) {
        if (a <= 0.003f) {
            return;
        }
        BufferBuilder v = buf();
        float minX = (float) (x0-originX), minY = (float) (y0-originY), minZ = (float) (z0-originZ);
        float maxX = (float) (x1-originX), maxY = (float) (y1-originY), maxZ = (float) (z1-originZ);
        // front
        v.addVertex(m, minX, minY, maxZ).setColor(r, g, b, a);
        v.addVertex(m, maxX, minY, maxZ).setColor(r, g, b, a);
        v.addVertex(m, maxX, maxY, maxZ).setColor(r, g, b, a);
        v.addVertex(m, minX, maxY, maxZ).setColor(r, g, b, a);
        // back
        v.addVertex(m, maxX, minY, minZ).setColor(r, g, b, a);
        v.addVertex(m, minX, minY, minZ).setColor(r, g, b, a);
        v.addVertex(m, minX, maxY, minZ).setColor(r, g, b, a);
        v.addVertex(m, maxX, maxY, minZ).setColor(r, g, b, a);
        // left
        v.addVertex(m, minX, minY, minZ).setColor(r, g, b, a);
        v.addVertex(m, minX, minY, maxZ).setColor(r, g, b, a);
        v.addVertex(m, minX, maxY, maxZ).setColor(r, g, b, a);
        v.addVertex(m, minX, maxY, minZ).setColor(r, g, b, a);
        // right
        v.addVertex(m, maxX, minY, maxZ).setColor(r, g, b, a);
        v.addVertex(m, maxX, minY, minZ).setColor(r, g, b, a);
        v.addVertex(m, maxX, maxY, minZ).setColor(r, g, b, a);
        v.addVertex(m, maxX, maxY, maxZ).setColor(r, g, b, a);
        // top
        v.addVertex(m, minX, maxY, maxZ).setColor(r, g, b, a);
        v.addVertex(m, maxX, maxY, maxZ).setColor(r, g, b, a);
        v.addVertex(m, maxX, maxY, minZ).setColor(r, g, b, a);
        v.addVertex(m, minX, maxY, minZ).setColor(r, g, b, a);
        // bottom
        v.addVertex(m, minX, minY, minZ).setColor(r, g, b, a);
        v.addVertex(m, maxX, minY, minZ).setColor(r, g, b, a);
        v.addVertex(m, maxX, minY, maxZ).setColor(r, g, b, a);
        v.addVertex(m, minX, minY, maxZ).setColor(r, g, b, a);
    }

    /** A single flat quad (used for tracer ribbons). */
    public void quad(Matrix4fc m, double ax, double ay, double az, double bx, double by, double bz,
                     double cx, double cy, double cz, double dx, double dy, double dz,
                     float r, float g, float b, float a) {
        if (a <= 0.003f) {
            return;
        }
        BufferBuilder v = buf();
        v.addVertex(m, (float) (ax-originX), (float) (ay-originY), (float) (az-originZ)).setColor(r, g, b, a);
        v.addVertex(m, (float) (bx-originX), (float) (by-originY), (float) (bz-originZ)).setColor(r, g, b, a);
        v.addVertex(m, (float) (cx-originX), (float) (cy-originY), (float) (cz-originZ)).setColor(r, g, b, a);
        v.addVertex(m, (float) (dx-originX), (float) (dy-originY), (float) (dz-originZ)).setColor(r, g, b, a);
    }

    /** Uploads and draws everything collected this frame, then resets. */
    public void flush(Minecraft mc) {
        if (buffer == null) {
            return;
        }
        MeshData mesh = buffer.buildOrThrow();
        buffer = null;
        MeshData.DrawState state = mesh.drawState();
        VertexFormat format = state.format();

        try {
            GpuBuffer vertices = upload(state, format, mesh);
            draw(mc, mesh, state, vertices);
            vertexBuffer.rotate();
        } finally {
            mesh.close();
        }
    }

    private GpuBuffer upload(MeshData.DrawState state, VertexFormat format, MeshData mesh) {
        int size = state.vertexCount() * format.getVertexSize();

        if (vertexBuffer == null || vertexBuffer.size() < size) {
            if (vertexBuffer != null) {
                vertexBuffer.close();
            }
            vertexBuffer = new MappableRingBuffer(
                    () -> "nimbus " + label + " vertex buffer",
                    GpuBuffer.USAGE_VERTEX | GpuBuffer.USAGE_MAP_WRITE,
                    size);
        }

        CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
        try (GpuBuffer.MappedView view = encoder.mapBuffer(
                vertexBuffer.currentBuffer().slice(0, mesh.vertexBuffer().remaining()), false, true)) {
            MemoryUtil.memCopy(mesh.vertexBuffer(), view.data());
        }
        return vertexBuffer.currentBuffer();
    }

    private void draw(Minecraft mc, MeshData mesh, MeshData.DrawState state, GpuBuffer vertices) {
        GpuBuffer indices;
        VertexFormat.IndexType indexType;

        if (pipeline.getVertexFormatMode() == VertexFormat.Mode.QUADS) {
            mesh.sortQuads(allocator, RenderSystem.getProjectionType().vertexSorting());
            indices = pipeline.getVertexFormat().uploadImmediateIndexBuffer(mesh.indexBuffer());
            indexType = mesh.drawState().indexType();
        } else {
            RenderSystem.AutoStorageIndexBuffer sequential =
                    RenderSystem.getSequentialBuffer(pipeline.getVertexFormatMode());
            indices = sequential.getBuffer(state.indexCount());
            indexType = sequential.type();
        }

        GpuBufferSlice transforms = RenderSystem.getDynamicUniforms()
                .writeTransform(RenderSystem.getModelViewMatrix(), COLOR_MODULATOR, MODEL_OFFSET, TEXTURE_MATRIX);

        try (RenderPass pass = RenderSystem.getDevice()
                .createCommandEncoder()
                .createRenderPass(
                        () -> "nimbus " + label + " render pass",
                        mc.getMainRenderTarget().getColorTextureView(),
                        OptionalInt.empty(),
                        mc.getMainRenderTarget().getDepthTextureView(),
                        OptionalDouble.empty())) {
            pass.setPipeline(pipeline);
            RenderSystem.bindDefaultUniforms(pass);
            pass.setUniform("DynamicTransforms", transforms);
            pass.setVertexBuffer(0, vertices);
            pass.setIndexBuffer(indices, indexType);
            pass.drawIndexed(0, 0, state.indexCount(), 1);
        }

    }

    public void close() {
        allocator.close();
        if (vertexBuffer != null) {
            vertexBuffer.close();
            vertexBuffer = null;
        }
    }
}

