package com.drehverschluss.hudscope.layer;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexFormatElement;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.lwjgl.opengl.GL11;

/**
 * Finds out where a HUD layer draws: reads the corners of its draw calls ({@code mixin.BufferUploaderMixin}) between {@link #begin} and
 * {@link #end}. Transparent corners do not count, what a clip cuts away neither. The caller flushes the graphics before both.
 * <p>
 * What is far apart is kept apart ({@link #GAP}): a mod may draw two things in one layer.
 */
public final class LayerCapture {
    /** GUI pixels between two things in one layer. */
    public static final double GAP = 16;
    /** More separate things than this are put together. */
    private static final int MOST = 8;
    private static final int VISIBLE_ALPHA = 4;

    private static boolean on;
    private static boolean dry;
    private static List<LayerBox> found = new ArrayList<>();
    private static LayerBox last;
    /** Also keeps the draw calls; null: only looks where they are. */
    private static LayerRecording recording;

    private LayerCapture() {}

    /**
     * @param dryRun nothing is drawn, only looked at
     * @param record keep the draw calls for a picture
     */
    public static void begin(boolean dryRun, boolean record) {
        recording = record ? new LayerRecording() : null;
        found = new ArrayList<>();
        last = null;
        dry = dryRun;
        on = true;
    }

    /** The boxes of what was drawn since {@link #begin} in GUI pixels, empty: nothing. */
    public static List<LayerBox> end() {
        on = false;
        dry = false;
        if (last != null) {
            add(last);
            last = null;
        }
        return List.copyOf(found);
    }

    /**
     * What was drawn between the last {@link #begin} and {@link #end}, one shot for each box in the same order; empty: not recorded, or it
     * cannot be drawn again.
     *
     * @param boxes the answer of {@link #end}
     * @param shift how the layer was moved; null: not at all
     */
    public static List<LayerShot> shots(List<LayerBox> boxes, LayerPlacement.Shift shift) {
        LayerRecording done = recording;
        recording = null;
        if (done == null || !done.usable()) {
            return List.of();
        }
        return boxes.stream().map(box -> {
            LayerBox whole = done.whole(box);
            return new LayerShot(done, whole, shift == null ? whole : shift.undo(whole), done.alpha(box));
        }).toList();
    }

    public static boolean running() {
        return on;
    }

    /** One draw call. @return true: do not draw it */
    public static boolean mesh(MeshData mesh, boolean shader) {
        MeshData.DrawState state = mesh.drawState();
        VertexFormat format = state.format();
        if (format.contains(VertexFormatElement.POSITION)) {
            read(mesh.vertexBuffer(), format, state);
        }
        if (recording != null) {
            try {
                recording.add(mesh, shader);
            } catch (RuntimeException | LinkageError e) {
                recording = null;
                LayerPicture.fail(e);
            }
        }
        return dry;
    }

    private static void read(ByteBuffer b, VertexFormat format, MeshData.DrawState state) {
        int start = b.position();
        int size = format.getVertexSize();
        int position = format.getOffset(VertexFormatElement.POSITION);
        int color = format.contains(VertexFormatElement.COLOR) ? format.getOffset(VertexFormatElement.COLOR) : -1;
        LayerBox clip = clip();
        Matrix4f view = RenderSystem.getModelViewMatrix();
        Vector3f v = new Vector3f();
        // everything else is looked at as a whole
        int step = state.mode() == VertexFormat.Mode.QUADS ? 4 : state.vertexCount();
        for (int i = 0; step > 0 && i + step <= state.vertexCount(); i += step) {
            int alpha = color < 0 ? 255 : 0;
            double left = Double.MAX_VALUE;
            double top = Double.MAX_VALUE;
            double right = -Double.MAX_VALUE;
            double bottom = -Double.MAX_VALUE;
            for (int k = i; k < i + step; k++) {
                int at = start + k * size;
                alpha = color < 0 ? alpha : Math.max(alpha, b.get(at + color + 3) & 0xFF);
                v.set(b.getFloat(at + position), b.getFloat(at + position + 4), b.getFloat(at + position + 8)).mulPosition(view);
                left = Math.min(left, v.x);
                top = Math.min(top, v.y);
                right = Math.max(right, v.x);
                bottom = Math.max(bottom, v.y);
            }
            if (clip != null) {
                left = Math.max(left, clip.left());
                top = Math.max(top, clip.top());
                right = Math.min(right, clip.right());
                bottom = Math.min(bottom, clip.bottom());
            }
            if (alpha >= VISIBLE_ALPHA && right > left && bottom > top) {
                LayerBox piece = new LayerBox(left, top, right, bottom);
                piece(piece);
                if (recording != null) {
                    recording.piece(piece, alpha / 255.0);
                }
            }
        }
    }

    /** The clip in GUI pixels, null: none. */
    private static LayerBox clip() {
        if (!GL11.glIsEnabled(GL11.GL_SCISSOR_TEST)) {
            return null;
        }
        int[] r = new int[4];
        GL11.glGetIntegerv(GL11.GL_SCISSOR_BOX, r);
        double gui = Minecraft.getInstance().getWindow().getGuiScale();
        double bottom = (Minecraft.getInstance().getWindow().getHeight() - r[1]) / gui;
        return new LayerBox(r[0] / gui, bottom - r[3] / gui, (r[0] + r[2]) / gui, bottom);
    }

    /** Letters of a text follow each other, so most pieces go to the last box. */
    private static void piece(LayerBox piece) {
        if (last == null) {
            last = piece;
        } else if (last.near(piece, GAP)) {
            last = last.around(piece);
        } else {
            add(last);
            last = piece;
        }
    }

    private static void add(LayerBox box) {
        merge(found, box, GAP, MOST);
    }

    /** Adds the box to the list, together with all boxes it touches or comes closer to than the gap. */
    static void merge(List<LayerBox> boxes, LayerBox box, double gap, int most) {
        LayerBox all = box;
        boolean again = true;
        while (again) {
            again = false;
            for (int i = boxes.size() - 1; i >= 0; i--) {
                if (boxes.get(i).near(all, gap)) {
                    all = all.around(boxes.remove(i));
                    again = true;
                }
            }
        }
        if (boxes.size() >= most) {
            all = all.around(boxes.remove(boxes.size() - 1));
            merge(boxes, all, gap, most);
            return;
        }
        boxes.add(all);
    }
}
