package com.drehverschluss.hudscope.layer;

import com.drehverschluss.hudscope.mixin.RenderSystemAccessor;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.platform.Window;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.VertexSorting;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;
import org.joml.Matrix4fStack;
import org.joml.Vector3f;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL14;
import org.lwjgl.system.MemoryUtil;

/**
 * The draw calls of one HUD layer in one frame, so a picture of it can be made later ({@link #image}), when nobody minds: during the game
 * only the corners are copied. The picture has a transparent background, the calls are drawn again into an empty one.
 * <p>
 * The textures and shaders are only named, so a recording is worth nothing after the resources were reloaded.
 */
final class LayerRecording {
    private static final int TEXTURES = 3;
    private static final int MOST_BYTES = 2 * 1024 * 1024;
    private static final int LARGEST = 2048;

    private record Call(byte[] corners, MeshData.DrawState state, ShaderInstance shader, int[] textures, float[] color, Matrix4f view,
            Matrix4f projection, Vector3f[] lights, boolean blend, int source, int target, boolean depth, int depthTest, boolean cull, int[] clip) {}

    private record Piece(LayerBox box, double alpha) {}

    private final List<Call> calls = new ArrayList<>();
    private final List<Piece> pieces = new ArrayList<>();
    private final int width;
    private final int height;
    private final double gui;
    private int bytes;
    /** Something in it cannot be drawn again. */
    private boolean broken;

    LayerRecording() {
        Window window = Minecraft.getInstance().getWindow();
        width = window.getWidth();
        height = window.getHeight();
        gui = window.getGuiScale();
    }

    /** One draw call, before it is drawn. @param shader the game sets up the shader for it; else a mod did and nobody knows how */
    void add(MeshData mesh, boolean shader) {
        ByteBuffer from = mesh.vertexBuffer();
        bytes += from.remaining();
        ShaderInstance with = RenderSystem.getShader();
        if (broken || !shader || with == null || bytes > MOST_BYTES) {
            broken = true;
            calls.clear();
            return;
        }
        byte[] corners = new byte[from.remaining()];
        from.duplicate().get(corners);
        int[] textures = new int[TEXTURES];
        for (int i = 0; i < TEXTURES; i++) {
            textures[i] = RenderSystem.getShaderTexture(i);
        }
        int[] clip = null;
        if (GL11.glIsEnabled(GL11.GL_SCISSOR_TEST)) {
            clip = new int[4];
            GL11.glGetIntegerv(GL11.GL_SCISSOR_BOX, clip);
        }
        calls.add(new Call(corners, mesh.drawState(), with, textures, RenderSystem.getShaderColor().clone(), new Matrix4f(RenderSystem.getModelViewMatrix()),
                new Matrix4f(RenderSystem.getProjectionMatrix()), RenderSystemAccessor.hudscope$lights().clone(), GL11.glIsEnabled(GL11.GL_BLEND),
                GL11.glGetInteger(GL14.GL_BLEND_SRC_RGB), GL11.glGetInteger(GL14.GL_BLEND_DST_RGB), GL11.glIsEnabled(GL11.GL_DEPTH_TEST),
                GL11.glGetInteger(GL11.GL_DEPTH_FUNC), GL11.glIsEnabled(GL11.GL_CULL_FACE), clip));
    }

    /** Something visible in the call that is being added. @param alpha of its corners, 0 to 1 */
    void piece(LayerBox box, double alpha) {
        pieces.add(new Piece(box, alpha * RenderSystem.getShaderColor()[3]));
    }

    boolean usable() {
        return !broken && !calls.isEmpty();
    }

    /** How solid the most solid thing in this box is: less than 1 while it fades in or out. */
    double alpha(LayerBox box) {
        return pieces.stream().filter(piece -> piece.box.near(box, 0)).mapToDouble(Piece::alpha).max().orElse(0);
    }

    /** The whole screen pixels around the box, in GUI pixels, cut at the edges of the screen. */
    LayerBox whole(LayerBox box) {
        return new LayerBox(Math.max(0, Mth.floor(box.left() * gui + 1e-3)) / gui, Math.max(0, Mth.floor(box.top() * gui + 1e-3)) / gui,
                Math.min(width, Mth.ceil(box.right() * gui - 1e-3)) / gui, Math.min(height, Mth.ceil(box.bottom() * gui - 1e-3)) / gui);
    }

    /** Draws what is in the box ({@link #whole}) into a picture; null: there is none. Leaves the state of the game as it was. */
    NativeImage image(LayerBox box) {
        int left = (int) Math.round(box.left() * gui);
        int top = (int) Math.round(box.top() * gui);
        int w = (int) Math.round(box.right() * gui) - left;
        int h = (int) Math.round(box.bottom() * gui) - top;
        if (!usable() || w < 1 || h < 1 || w > LARGEST || h > LARGEST) {
            return null;
        }
        boolean blend = GL11.glIsEnabled(GL11.GL_BLEND);
        boolean depth = GL11.glIsEnabled(GL11.GL_DEPTH_TEST);
        boolean cull = GL11.glIsEnabled(GL11.GL_CULL_FACE);
        int depthTest = GL11.glGetInteger(GL11.GL_DEPTH_FUNC);
        float[] color = RenderSystem.getShaderColor().clone();
        Vector3f[] lights = RenderSystemAccessor.hudscope$lights().clone();
        ShaderInstance shader = RenderSystem.getShader();
        int[] textures = new int[TEXTURES];
        for (int i = 0; i < TEXTURES; i++) {
            textures[i] = RenderSystem.getShaderTexture(i);
        }
        Matrix4fStack view = RenderSystem.getModelViewStack();
        RenderTarget empty = new TextureTarget(w, h, true, Minecraft.ON_OSX);
        RenderSystem.backupProjectionMatrix();
        view.pushMatrix();
        try {
            empty.setClearColor(0, 0, 0, 0);
            empty.clear(Minecraft.ON_OSX);
            empty.bindWrite(false);
            // the whole screen, moved so that the box is what lies on the picture
            int down = height - top - h;
            RenderSystem.viewport(-left, -down, width, height);
            for (Call call : calls) {
                draw(call, view, left, down);
            }
            RenderSystem.disableScissor();
            NativeImage image = new NativeImage(w, h, false);
            empty.bindRead();
            image.downloadTexture(0, false);
            empty.unbindRead();
            image.flipY();
            plain(image);
            return image;
        } finally {
            view.popMatrix();
            RenderSystem.applyModelViewMatrix();
            RenderSystem.restoreProjectionMatrix();
            empty.destroyBuffers();
            Minecraft.getInstance().getMainRenderTarget().bindWrite(true);
            set(blend, RenderSystem::enableBlend, RenderSystem::disableBlend);
            set(depth, RenderSystem::enableDepthTest, RenderSystem::disableDepthTest);
            set(cull, RenderSystem::enableCull, RenderSystem::disableCull);
            RenderSystem.defaultBlendFunc();
            RenderSystem.depthFunc(depthTest);
            RenderSystem.setShaderColor(color[0], color[1], color[2], color[3]);
            RenderSystem.setShaderLights(lights[0], lights[1]);
            RenderSystem.setShader(() -> shader);
            for (int i = 0; i < TEXTURES; i++) {
                RenderSystem.setShaderTexture(i, textures[i]);
            }
        }
    }

    private static void draw(Call call, Matrix4fStack view, int left, int down) {
        RenderSystem.setProjectionMatrix(call.projection, VertexSorting.ORTHOGRAPHIC_Z);
        view.set(call.view);
        RenderSystem.applyModelViewMatrix();
        set(call.blend, RenderSystem::enableBlend, RenderSystem::disableBlend);
        // the colours as the layer wants them; how solid the picture gets is counted along, light on top does not make it more solid
        boolean light = call.target == GL11.GL_ONE;
        RenderSystem.blendFuncSeparate(call.source, call.target, light ? GL11.GL_ZERO : GL11.GL_ONE, light ? GL11.GL_ONE : GL11.GL_ONE_MINUS_SRC_ALPHA);
        set(call.depth, RenderSystem::enableDepthTest, RenderSystem::disableDepthTest);
        RenderSystem.depthFunc(call.depthTest);
        set(call.cull, RenderSystem::enableCull, RenderSystem::disableCull);
        if (call.clip != null) {
            RenderSystem.enableScissor(call.clip[0] - left, call.clip[1] - down, call.clip[2], call.clip[3]);
        } else {
            RenderSystem.disableScissor();
        }
        RenderSystem.setShaderColor(call.color[0], call.color[1], call.color[2], call.color[3]);
        RenderSystem.setShaderLights(call.lights[0], call.lights[1]);
        RenderSystem.setShader(() -> call.shader);
        for (int i = 0; i < TEXTURES; i++) {
            RenderSystem.setShaderTexture(i, call.textures[i]);
        }
        try (ByteBufferBuilder buffer = new ByteBufferBuilder(call.corners.length)) {
            MemoryUtil.memByteBuffer(buffer.reserve(call.corners.length), call.corners.length).put(call.corners);
            BufferUploader.drawWithShader(new MeshData(buffer.build(), call.state));
        }
    }

    private static void set(boolean on, Runnable enable, Runnable disable) {
        (on ? enable : disable).run();
    }

    /** Blending into an empty picture leaves colours that are multiplied with their alpha already. */
    private static void plain(NativeImage image) {
        for (int y = 0; y < image.getHeight(); y++) {
            for (int x = 0; x < image.getWidth(); x++) {
                int c = image.getPixelRGBA(x, y);
                int a = FastColor.ABGR32.alpha(c);
                if (a > 0 && a < 255) {
                    image.setPixelRGBA(x, y, FastColor.ABGR32.color(a, up(FastColor.ABGR32.blue(c), a), up(FastColor.ABGR32.green(c), a), up(FastColor.ABGR32.red(c), a)));
                }
            }
        }
    }

    private static int up(int channel, int alpha) {
        return Math.min(255, (channel * 255 + alpha / 2) / alpha);
    }
}
