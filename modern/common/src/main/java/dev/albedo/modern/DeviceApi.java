package dev.albedo.modern;

//? if gpu_device || renderpearl {
//? if gpu_device {
/*import com.mojang.blaze3d.opengl.GlTexture;
import com.mojang.blaze3d.textures.GpuTexture;
*///?}
//? if device_sky {
/*import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.shaders.UniformType;
import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.textures.AddressMode;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.vertex.VertexFormat;
import dev.albedo.core.shader.ShaderSource;
import net.minecraft.client.Minecraft;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Vector3f;
//? if >=26.2 {
import com.mojang.blaze3d.GpuFormat;
import com.mojang.blaze3d.PrimitiveTopology;
import com.mojang.blaze3d.pipeline.BindGroupLayout;
import net.minecraft.client.renderer.BindGroupLayouts;
import java.util.Optional;
//?} else {
/^import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.textures.TextureFormat;
import java.util.OptionalInt;
^///?}
//? if >=26.1 {
import com.mojang.blaze3d.pipeline.ColorTargetState;
import com.mojang.blaze3d.pipeline.DepthStencilState;
import com.mojang.blaze3d.platform.CompareOp;
//?} else {
/^import com.mojang.blaze3d.platform.DepthTestFunction;
^///?}
//? if >=1.21.11 {
import com.mojang.blaze3d.textures.GpuSampler;
//?}
*///?}
//? if renderpearl {
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.commands.CommandEncoder;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.textures.AddressMode;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.renderpearl.api.textures.GpuSampler;
import com.mojang.renderpearl.api.textures.GpuTexture;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import java.util.Optional;
//?}
//? if device_sky || renderpearl {
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import org.joml.Vector4f;
//? if >=26.2 {
import org.joml.Vector4fc;
//?}
import org.lwjgl.system.MemoryUtil;

import java.nio.ByteBuffer;
import java.util.OptionalDouble;
//?}

// The calls of the GPU device that changed from 1.21.5 to 26.3, for GL unwrapping, the sky and the Chroma pass.
final class DeviceApi {
    //? if >=26.2 {
    private static final Vector4fc CLEAR_BLACK = new Vector4f(0f, 0f, 0f, 1f);
    private static final Vector4fc CLEAR_EMPTY = new Vector4f(0f, 0f, 0f, 0f);
    //?}

    private DeviceApi() {}

    //? if gpu_device {
    /*// The GL name of a GPU texture, unwrapping NeoForge validation wrappers.
    static int glId(GpuTexture texture) {
        // The validation layer of NeoForge gives a wrapper of the GL texture.
        while (!(texture instanceof GlTexture)) {
            try {
                texture = (GpuTexture) texture.getClass().getMethod("getRealTexture").invoke(texture);
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException("the GPU texture is not a GL texture: " + texture.getClass().getName(), e);
            }
        }
        return ((GlTexture) texture).glId();
    }
    *///?}

    //? if device_sky {
    /*static RenderPipeline.Builder state(RenderPipeline.Builder builder, boolean additive, boolean depthTest) {
        return state(builder, additive, depthTest, false);
    }

    // The blend and the depth state of a pipeline, which the builder takes in other calls from 26.1, and with a reversed depth
    // buffer from 26.2, where the test passes the far depth 0 of the sky. The GL writes no depth without the depth test.
    static RenderPipeline.Builder state(RenderPipeline.Builder builder, boolean additive, boolean depthTest, boolean depthWrite) {
        //? if >=26.2 {
        return builder.withColorTargetState(additive ? new ColorTargetState(BlendFunction.ADDITIVE) : ColorTargetState.DEFAULT)
                .withDepthStencilState(new DepthStencilState(depthTest ? CompareOp.GREATER_THAN_OR_EQUAL : CompareOp.ALWAYS_PASS, depthWrite));
        //?} elif >=26.1 {
        /^return builder.withColorTargetState(additive ? new ColorTargetState(BlendFunction.ADDITIVE) : ColorTargetState.DEFAULT)
                .withDepthStencilState(new DepthStencilState(depthTest ? CompareOp.LESS_THAN_OR_EQUAL : CompareOp.ALWAYS_PASS, depthWrite));
        ^///?} else {
        /^if (additive) builder.withBlend(BlendFunction.ADDITIVE);
        else builder.withoutBlend();
        return builder.withDepthWrite(depthWrite)
                .withDepthTestFunction(depthTest ? DepthTestFunction.LEQUAL_DEPTH_TEST : DepthTestFunction.NO_DEPTH_TEST);
        ^///?}
    }

    // The pipeline state for a pass with no depth view: from 26.2 it has no depth state, because Vulkan builds the variant for such a pass only then.
    static RenderPipeline.Builder colorOnly(RenderPipeline.Builder builder) {
        //? if >=26.2 {
        return builder.withColorTargetState(ColorTargetState.DEFAULT);
        //?} else {
        /^return state(builder, false, false);
        ^///?}
    }

    // The blocks of the transforms of the game that the sky draws read, the globals, the projection and the transform of the draw.
    static RenderPipeline.Builder transformBlocks(RenderPipeline.Builder builder) {
        //? if >=26.2 {
        return builder.withBindGroupLayout(BindGroupLayouts.GLOBALS).withBindGroupLayout(BindGroupLayouts.PROJECTION)
                .withBindGroupLayout(BindGroupLayouts.DYNAMIC_TRANSFORMS);
        //?} else {
        /^return builder.withUniform("DynamicTransforms", UniformType.UNIFORM_BUFFER).withUniform("Projection", UniformType.UNIFORM_BUFFER);
        ^///?}
    }

    static RenderPipeline.Builder uniformBlock(RenderPipeline.Builder builder, String name) {
        //? if >=26.2 {
        return builder.withBindGroupLayout(BindGroupLayout.builder().withUniform(name, UniformType.UNIFORM_BUFFER).build());
        //?} else {
        /^return builder.withUniform(name, UniformType.UNIFORM_BUFFER);
        ^///?}
    }

    static RenderPipeline.Builder sampler(RenderPipeline.Builder builder, String name) {
        //? if >=26.2 {
        return builder.withBindGroupLayout(BindGroupLayout.builder().withSampler(name).build());
        //?} else {
        /^return builder.withSampler(name);
        ^///?}
    }

    // Triangles with this vertex format, or with no vertex buffer when the format is null.
    static RenderPipeline.Builder triangles(RenderPipeline.Builder builder, VertexFormat format) {
        //? if >=26.2 {
        builder.withPrimitiveTopology(PrimitiveTopology.TRIANGLES);
        return format == null ? builder : builder.withVertexBinding(0, format);
        //?} else {
        /^return builder.withVertexFormat(format == null ? DefaultVertexFormat.EMPTY : format, VertexFormat.Mode.TRIANGLES);
        ^///?}
    }

    // True when the device is the OpenGL one, which the raw GL calls of the sharp sky need; before 26.2 it always is.
    static boolean isGl() {
        //? if >=26.2 {
        return "OpenGL".equals(RenderSystem.getDevice().getDeviceInfo().backendName());
        //?} else {
        /^return true;
        ^///?}
    }

    static RenderTarget mainTarget() {
        //? if >=26.2 {
        return Minecraft.getInstance().gameRenderer.mainRenderTarget();
        //?} else {
        /^return Minecraft.getInstance().getMainRenderTarget();
        ^///?}
    }

    static Matrix4fc modelView() {
        //? if >=26.2 {
        return RenderSystem.getModelViewMatrixCopy();
        //?} else {
        /^return RenderSystem.getModelViewMatrix();
        ^///?}
    }

    // The dialect of the shader text of the mod: the depth buffer is reversed from 26.2, and the clip volume can start at 0.
    static ShaderSource.Dialect dialect() {
        //? if >=26.2 {
        return RenderSystem.getDevice().getDeviceInfo().isZZeroToOne()
                ? ShaderSource.Dialect.BLOCKS_330_REVERSED_ZERO_TO_ONE : ShaderSource.Dialect.BLOCKS_330_REVERSED;
        //?} else {
        /^return ShaderSource.Dialect.BLOCKS_330;
        ^///?}
    }

    static void draw(RenderPass pass, GpuBuffer vertices, int count) {
        draw(pass, vertices, 0, count);
    }

    // The transforms of a draw with this model view matrix and color modulator.
    static GpuBufferSlice transforms(Matrix4f modelView, Vector4f color) {
        //? if >=1.21.11 {
        return RenderSystem.getDynamicUniforms().writeTransform(modelView, color, new Vector3f(), new Matrix4f());
        //?} else {
        /^return RenderSystem.getDynamicUniforms().writeTransform(modelView, color, new Vector3f(), new Matrix4f(), 0f);
        ^///?}
    }
    *///?}

    //? if device_sky || renderpearl {
    // A vertex buffer of triangles from the numbers x, y, z, u, v of each vertex.
    static GpuBuffer vertexBuffer(String label, float[] v) {
        try (ByteBufferBuilder bytes = ByteBufferBuilder.exactlySized(v.length / 5 * DefaultVertexFormat.POSITION_TEX.getVertexSize())) {
            //? if >=26.2 {
            BufferBuilder b = new BufferBuilder(bytes, PrimitiveTopology.TRIANGLES, DefaultVertexFormat.POSITION_TEX);
            //?} else {
            /*BufferBuilder b = new BufferBuilder(bytes, VertexFormat.Mode.TRIANGLES, DefaultVertexFormat.POSITION_TEX);
            *///?}
            for (int i = 0; i < v.length; i += 5) b.addVertex(v[i], v[i + 1], v[i + 2]).setUv(v[i + 3], v[i + 4]);
            try (MeshData mesh = b.buildOrThrow()) {
                return RenderSystem.getDevice().createBuffer(() -> label, GpuBuffer.USAGE_VERTEX, mesh.vertexBuffer());
            }
        }
    }

    // A uniform buffer with a block of a program, which writeToBuffer can change.
    static GpuBuffer uniformBuffer(String label, float[] values) {
        ByteBuffer bytes = MemoryUtil.memAlloc(values.length * 4);
        try {
            bytes.asFloatBuffer().put(values);
            return RenderSystem.getDevice().createBuffer(() -> label, GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_COPY_DST, bytes);
        } finally {
            MemoryUtil.memFree(bytes);
        }
    }

    // Binds a texture to a sampler of the pass with linear filters, with a repeat around the sky and a clamp at its poles.
    static void bindSky(RenderPass pass, String sampler, GpuTextureView view) {
        bindSky(pass, sampler, view, false);
    }

    static void bindSky(RenderPass pass, String sampler, GpuTextureView view, boolean mipmaps) {
        //? if >=1.21.11 {
        bindTexture(pass, sampler, view, RenderSystem.getSamplerCache().getSampler(AddressMode.REPEAT, AddressMode.CLAMP_TO_EDGE,
                FilterMode.LINEAR, FilterMode.LINEAR, mipmaps));
        //?} else {
        /*view.texture().setAddressMode(AddressMode.REPEAT, AddressMode.CLAMP_TO_EDGE);
        view.texture().setTextureFilter(FilterMode.LINEAR, mipmaps);
        pass.bindSampler(sampler, view);
        *///?}
    }

    // Binds a texture with no mipmaps to a sampler of the pass, with a clamp at the edges.
    static void bindClamped(RenderPass pass, String sampler, GpuTextureView view, FilterMode filter) {
        //? if device_chroma {
        bindTexture(pass, sampler, view, RenderSystem.getSamplerCache().getClampToEdge(filter));
        //?} else {
        /*view.texture().setAddressMode(AddressMode.CLAMP_TO_EDGE, AddressMode.CLAMP_TO_EDGE);
        view.texture().setTextureFilter(filter, false);
        pass.bindSampler(sampler, view);
        *///?}
    }

    static int maxTextureSize() {
        //? if >=26.2 {
        return RenderSystem.getDevice().getDeviceInfo().limits().maxTextureSizeForFormat(GpuFormat.RGBA8_UNORM);
        //?} else {
        /*return RenderSystem.getDevice().getMaxTextureSize();
        *///?}
    }

    // A render pass that keeps the colors of the view, with no depth.
    static RenderPass pass(String label, GpuTextureView color) {
        return pass(label, color, false);
    }

    static RenderPass pass(String label, GpuTextureView color, boolean clear) {
        //? if >=26.4 {
        return RenderSystem.getDevice().createCommandEncoder().createRenderPass(() -> label,
                net.minecraft.client.renderer.RenderPassLayouts.COLOR_ONLY, color,
                clear ? Optional.of(CLEAR_BLACK) : Optional.empty());
        //?} elif >=26.2 {
        /*return RenderSystem.getDevice().createCommandEncoder().createRenderPass(() -> label, color,
                clear ? Optional.of(CLEAR_BLACK) : Optional.empty());
        *///?} else {
        /*return RenderSystem.getDevice().createCommandEncoder().createRenderPass(() -> label, color,
                clear ? OptionalInt.of(0xFF000000) : OptionalInt.empty());
        *///?}
    }

    // A render pass that keeps the colors and the depth of the views, or clears them to black with no alpha and to the far depth.
    static RenderPass pass(String label, GpuTextureView color, GpuTextureView depth, boolean clear) {
        //? if >=26.4 {
        return RenderSystem.getDevice().createCommandEncoder().createRenderPass(() -> label,
                net.minecraft.client.renderer.RenderPassLayouts.COLOR_DEPTH, color,
                clear ? Optional.of(CLEAR_EMPTY) : Optional.empty(), depth, clear ? OptionalDouble.of(0.0) : OptionalDouble.empty());
        //?} elif >=26.2 {
        /*return RenderSystem.getDevice().createCommandEncoder().createRenderPass(() -> label, color,
                clear ? Optional.of(CLEAR_EMPTY) : Optional.empty(), depth, clear ? OptionalDouble.of(0.0) : OptionalDouble.empty());
        *///?} else {
        /*return RenderSystem.getDevice().createCommandEncoder().createRenderPass(() -> label, color,
                clear ? OptionalInt.of(0) : OptionalInt.empty(), depth, clear ? OptionalDouble.of(1.0) : OptionalDouble.empty());
        *///?}
    }

    // Draws a part of the triangles in a vertex buffer.
    static void draw(RenderPass pass, GpuBuffer vertices, int first, int count) {
        //? if >=26.2 {
        pass.setVertexBuffer(0, vertices.slice());
        pass.draw(count, 1, first, 0);
        //?} else {
        /*pass.setVertexBuffer(0, vertices);
        pass.draw(first, count);
        *///?}
    }

    // Draws vertices that the vertex shader makes from their number alone.
    static void draw(RenderPass pass, int count) {
        //? if >=26.2 {
        pass.draw(count, 1, 0, 0);
        //?} else {
        /*pass.draw(0, count);
        *///?}
    }

    // Draws one triangle over the whole target, which the vertex shader makes from the vertex number alone. Before 1.21.11 the game
    // draws nothing without a vertex buffer, so the pass then gets one that no shader reads.
    static void drawFull(RenderPass pass, GpuBuffer unread) {
        //? if device_chroma {
        draw(pass, 3);
        //?} else {
        /*draw(pass, unread, 0, 3);
        *///?}
    }

    // A texture with 8 bits for each of the four channels.
    static GpuTexture texture(String label, int usage, int width, int height, int levels) {
        //? if >=26.2 {
        return RenderSystem.getDevice().createTexture(() -> label, usage, GpuFormat.RGBA8_UNORM, width, height, 1, levels);
        //?} else {
        /*return RenderSystem.getDevice().createTexture(() -> label, usage, TextureFormat.RGBA8, width, height, 1, levels);
        *///?}
    }

    // Writes RGBA bytes into a mip level of a texture.
    static void write(CommandEncoder encoder, GpuTexture texture, ByteBuffer rgba, int level, int width, int height) {
        //? if >=26.2 {
        encoder.writeToTexture(texture, rgba, level, 0, 0, 0, width, height);
        //?} elif >=1.21.10 {
        /*encoder.writeToTexture(texture, rgba, NativeImage.Format.RGBA, level, 0, 0, 0, width, height);
        *///?} else {
        /*encoder.writeToTexture(texture, rgba.asIntBuffer(), NativeImage.Format.RGBA, level, 0, 0, 0, width, height);
        *///?}
    }
    //?}

    //? if device_chroma {
    // The sampler with nearest filters and a clamp at the edges.
    static GpuSampler nearest() {
        return RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST);
    }

    static void bindTexture(RenderPass pass, String name, GpuTextureView view, GpuSampler sampler) {
        //? if renderpearl {
        pass.setUniform(name, view, sampler);
        //?} else {
        /*pass.bindTexture(name, view, sampler);
        *///?}
    }
    //?}
}
//?}
