package com.drehverschluss.hudscope.layer;

import com.drehverschluss.hudscope.Constants;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;

/**
 * How a HUD layer looked at one of its places when it was seen last. It is a {@link LayerRecording} until somebody wants to see or keep it, or
 * a file from an earlier session.
 */
final class LayerPicture {
    private static int count;
    /** Pictures do not work here; the layout editor goes on without them. */
    private static boolean failed;

    /** The place on a screen of the size 0, like {@link LayerSpot#box()}. */
    LayerBox box;
    /** How solid it was, less than 1 if it was fading. */
    final double alpha;
    private LayerRecording recording;
    private LayerBox recorded;
    private Path file;
    private DynamicTexture texture;
    private ResourceLocation id;
    private boolean gone;

    /** @param recorded where it is in the recording */
    LayerPicture(LayerBox box, double alpha, LayerRecording recording, LayerBox recorded) {
        this.box = box;
        this.alpha = alpha;
        this.recording = recording;
        this.recorded = recorded;
    }

    LayerPicture(LayerBox box, double alpha, Path file) {
        this.box = box;
        this.alpha = alpha;
        this.file = file;
    }

    static boolean failed() {
        return failed;
    }

    static void fail(Throwable e) {
        if (!failed) {
            failed = true;
            Constants.LOG.warn("Hudscope: cannot make pictures of the HUD layers, the layout editor shows boxes instead", e);
        }
    }

    /** Makes or reads the picture. @return false: there is none */
    boolean ready() {
        if (texture != null) {
            return true;
        }
        if (gone || failed) {
            return false;
        }
        try {
            NativeImage image = recording != null ? recording.image(recorded) : read();
            if (image != null) {
                texture = new DynamicTexture(image);
                id = ResourceLocation.fromNamespaceAndPath(Constants.MOD_ID, "seen_layer/" + count++);
                Minecraft.getInstance().getTextureManager().register(id, texture);
            }
        } catch (IOException e) {
            Constants.LOG.info("Hudscope: {} is not usable ({})", file, e.toString());
        } catch (RuntimeException | LinkageError e) {
            fail(e);
        }
        recording = null;
        gone = texture == null;
        return !gone;
    }

    private NativeImage read() throws IOException {
        if (file == null || !Files.exists(file)) {
            return null;
        }
        try (InputStream in = Files.newInputStream(file)) {
            return NativeImage.read(in);
        }
    }

    /** Draws it into this box, in GUI pixels. */
    void draw(GuiGraphics g, LayerBox to, double solid) {
        NativeImage image = texture.getPixels();
        g.pose().pushPose();
        g.pose().translate(to.left(), to.top(), 0);
        g.pose().scale((float) (to.width() / image.getWidth()), (float) (to.height() / image.getHeight()), 1);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        g.setColor(1, 1, 1, (float) Math.min(1, solid / Math.max(alpha, 0.1)));
        g.blit(id, 0, 0, 0, 0, image.getWidth(), image.getHeight(), image.getWidth(), image.getHeight());
        g.setColor(1, 1, 1, 1);
        g.pose().popPose();
    }

    /** Where it is kept; null: nowhere yet. */
    Path file() {
        return file;
    }

    /** Writes it there, a picture nobody has looked at yet is made now. @return false: there is none */
    boolean write(Path path) throws IOException {
        if (!ready()) {
            return false;
        }
        Files.createDirectories(path.getParent());
        texture.getPixels().writeToFile(path);
        file = path;
        return true;
    }

    /** The resources were reloaded: what was only recorded cannot be drawn any more. */
    void reloaded() {
        if (recording != null) {
            recording = null;
            gone = true;
        }
    }

    void close() {
        recording = null;
        gone = true;
        if (texture != null) {
            texture = null;
            Minecraft.getInstance().getTextureManager().release(id);
        }
    }
}
