package com.drehverschluss.hudscope.theme;

import com.drehverschluss.hudscope.Constants;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.platform.TextureUtil;
import com.mojang.blaze3d.systems.RenderSystem;
import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;

/**
 * The texture of a theme picture with a higher resolution (scale > 1): drawn smaller than it is, so it is filtered linearly with mipmaps
 * and clamped at its edges (the right orb frame is the left one mirrored, the belt is cut into parts). The mip levels are made here with
 * a box filter on premultiplied alpha, and the colour of every fully transparent pixel is taken from its neighbours, so the soft edges
 * get no dark or light seam.
 * <p>
 * The textures are made when they are first drawn (only the themes shown cost memory) under a location of their own,
 * {@code hudscope:scaled/<load>/<namespace>/<path>}; every resource reload releases them and starts a new {@code <load>}. Pictures of
 * scale 1 are never touched: they are the PNG itself, filtered NEAREST as before. One exception: a picture that is not the one of the
 * highest resource pack (a replaced graphic of "Forge" failed its check) cannot be bound by its path, so it gets a texture here too, at
 * scale 1 also NEAREST and without mipmaps. The other: a strip of pictures ({@link ThemeAnimation}) is cut into one texture per picture at
 * every scale, so neighbouring pictures never run into each other in the mipmaps.
 */
public final class ScaledTexture extends AbstractTexture {
    /** Mip levels beyond the one where one texel is one GUI pixel: for the smaller HUD stage and GUI scale 1. */
    private static final int EXTRA_LEVELS = 1;
    /** Rounds of passing colours into fully transparent pixels (each round one pixel further). */
    private static final int BLEED_ROUNDS = 4;

    private static final Set<ResourceLocation> REGISTERED = new HashSet<>();
    /** Strips of which some pictures have no texture yet: read once, kept until the last one has (or until the next reload). */
    private static final Map<String, Strip> STRIPS = new HashMap<>();
    private static int load;

    private final ResourceLocation source;
    private final int scale;
    private final String pack;
    /** The picture of a strip; null: the whole PNG. */
    private final Graphic.Slice slice;

    private static final class Strip {
        final NativeImage image;
        int left;

        Strip(NativeImage image, int left) {
            this.image = image;
            this.left = left;
        }
    }

    private ScaledTexture(Graphic graphic) {
        this.source = graphic.source();
        this.scale = graphic.scale();
        this.pack = graphic.pack();
        this.slice = graphic.slice();
    }

    /** Where the texture of a scaled picture (or of one from a lower resource pack) is registered in this load. */
    static ResourceLocation location(ResourceLocation source) {
        return ResourceLocation.fromNamespaceAndPath(Constants.MOD_ID, "scaled/" + load + "/" + source.getNamespace() + "/" + source.getPath());
    }

    /** The same for one picture of a strip. */
    static ResourceLocation location(ResourceLocation source, Graphic.Slice slice) {
        return location(source).withSuffix("/" + slice.index() + "-" + slice.count());
    }

    /** What to bind for a graphic: the PNG for scale 1, else its texture here, made at its first use. Render thread. */
    public static ResourceLocation texture(Graphic graphic) {
        if (graphic.texture() != graphic.source() && REGISTERED.add(graphic.texture())) {
            Minecraft.getInstance().getTextureManager().register(graphic.texture(), new ScaledTexture(graphic));
        }
        return graphic.texture();
    }

    /** Resource reload: frees the textures of the last load; the new load gets new locations. */
    static void releaseAll() {
        Set<ResourceLocation> old = Set.copyOf(REGISTERED);
        REGISTERED.clear();
        load++;
        if (old.isEmpty()) {
            return;
        }
        Runnable release = () -> {
            STRIPS.values().forEach(s -> s.image.close());
            STRIPS.clear();
            TextureManager textures = Minecraft.getInstance().getTextureManager();
            old.forEach(textures::release);
        };
        if (RenderSystem.isOnRenderThreadOrInit()) {
            release.run();
        } else {
            RenderSystem.recordRenderCall(release::run);
        }
    }

    /** How many textures of scaled pictures are made now (for tests). */
    public static int registered() {
        return REGISTERED.size();
    }

    /**
     * A resource reload of the texture manager would load it again from its PNG, which may be gone by then (pack switched off); Hudscope
     * releases these textures itself on the same reload and makes new ones when they are drawn.
     */
    @Override
    public void reset(TextureManager textures, ResourceManager manager, ResourceLocation path, java.util.concurrent.Executor executor) {
    }

    @Override
    public void load(ResourceManager manager) throws IOException {
        String key = source + "|" + pack + "|" + (slice != null ? slice.count() : 1);
        Strip strip = STRIPS.remove(key);
        NativeImage image = strip != null ? strip.image : read(manager);
        int[][] levels;
        int width;
        int height;
        boolean keep = false;
        try {
            width = image.getWidth();
            height = slice == null ? image.getHeight() : image.getHeight() / slice.count();
            int top = slice == null ? 0 : slice.index() * height;
            int[] argb = new int[width * height];
            for (int y = 0; y < height; y++) {
                for (int x = 0; x < width; x++) {
                    int abgr = image.getPixelRGBA(x, top + y);
                    argb[y * width + x] = abgr & 0xFF00FF00 | (abgr & 0xFF) << 16 | abgr >> 16 & 0xFF;
                }
            }
            levels = scale > 1 ? mipmaps(argb, width, height, maxLevel(width, height, scale)) : new int[][] {argb};
            int left = (strip != null ? strip.left : slice != null ? slice.count() : 1) - 1;
            if (left > 0) {
                STRIPS.put(key, new Strip(image, left));
                keep = true;
            }
        } finally {
            if (!keep) {
                image.close();
            }
        }
        int max = levels.length - 1;
        TextureUtil.prepareImage(getId(), max, width, height);
        for (int level = 0; level <= max; level++) {
            int w = Math.max(1, width >> level);
            int h = Math.max(1, height >> level);
            try (NativeImage picture = new NativeImage(w, h, false)) {
                int[] px = levels[level];
                for (int y = 0; y < h; y++) {
                    for (int x = 0; x < w; x++) {
                        int c = px[y * w + x];
                        picture.setPixelRGBA(x, y, c & 0xFF00FF00 | (c & 0xFF) << 16 | c >> 16 & 0xFF);
                    }
                }
                // blur, clamp, mipmap; the image is closed by the try
                picture.upload(level, 0, 0, 0, 0, w, h, scale > 1, true, max > 0, false);
            }
        }
    }

    private NativeImage read(ResourceManager manager) throws IOException {
        try (InputStream in = resource(manager).open()) {
            return NativeImage.read(in);
        }
    }

    /** The picture of the pack the graphic was read from; normally the highest one. */
    private Resource resource(ResourceManager manager) throws IOException {
        Resource top = manager.getResourceOrThrow(source);
        if (top.sourcePackId().equals(pack)) {
            return top;
        }
        return manager.getResourceStack(source).stream().filter(r -> r.sourcePackId().equals(pack)).findFirst().orElse(top);
    }

    /** The last mip level: one texel per GUI pixel (log2 of the scale) and {@link #EXTRA_LEVELS} more, while the picture is that large. */
    static int maxLevel(int width, int height, int scale) {
        int level = 32 - Integer.numberOfLeadingZeros(scale - 1) + EXTRA_LEVELS;
        while (level > 0 && (width >> level < 1 || height >> level < 1)) {
            level--;
        }
        return level;
    }

    /** Level 0 and every smaller level (each half as large, rounded down as GL wants it), all with bled colours. */
    static int[][] mipmaps(int[] argb, int width, int height, int max) {
        int[][] levels = new int[max + 1][];
        levels[0] = bleed(argb.clone(), width, height);
        for (int level = 1; level <= max; level++) {
            int w = Math.max(1, width >> level);
            int h = Math.max(1, height >> level);
            levels[level] = bleed(shrink(argb, width, height, w, h), w, h);
        }
        return levels;
    }

    /** Area average of the source onto w x h with premultiplied alpha (exact for any ratio, also for odd sizes). */
    static int[] shrink(int[] src, int sw, int sh, int w, int h) {
        double fx = (double) sw / w;
        double fy = (double) sh / h;
        int[] out = new int[w * h];
        for (int y = 0; y < h; y++) {
            double y0 = y * fy;
            double y1 = y0 + fy;
            for (int x = 0; x < w; x++) {
                double x0 = x * fx;
                double x1 = x0 + fx;
                double a = 0;
                double r = 0;
                double g = 0;
                double b = 0;
                double area = 0;
                for (int sy = (int) y0; sy < Math.min(sh, Math.ceil(y1)); sy++) {
                    double wy = Math.min(sy + 1, y1) - Math.max(sy, y0);
                    for (int sx = (int) x0; sx < Math.min(sw, Math.ceil(x1)); sx++) {
                        double wgt = wy * (Math.min(sx + 1, x1) - Math.max(sx, x0));
                        int c = src[sy * sw + sx];
                        double al = (c >>> 24) / 255.0;
                        a += wgt * al;
                        r += wgt * al * (c >> 16 & 255);
                        g += wgt * al * (c >> 8 & 255);
                        b += wgt * al * (c & 255);
                        area += wgt;
                    }
                }
                if (a <= 0) {
                    continue;
                }
                int alpha = (int) Math.round(a / area * 255);
                out[y * w + x] = alpha << 24 | clamp(r / a) << 16 | clamp(g / a) << 8 | clamp(b / a);
            }
        }
        return out;
    }

    /**
     * Fully transparent pixels next to coloured ones take the average colour of those (alpha stays 0), {@link #BLEED_ROUNDS} pixels
     * deep, so linear filtering at a soft edge mixes in the colour of the edge instead of black.
     */
    static int[] bleed(int[] px, int w, int h) {
        boolean[] known = new boolean[w * h];
        for (int i = 0; i < px.length; i++) {
            known[i] = px[i] >>> 24 != 0;
        }
        for (int round = 0; round < BLEED_ROUNDS; round++) {
            int[] next = px.clone();
            boolean[] nextKnown = known.clone();
            boolean any = false;
            for (int y = 0; y < h; y++) {
                for (int x = 0; x < w; x++) {
                    int i = y * w + x;
                    if (known[i]) {
                        continue;
                    }
                    int n = 0;
                    int r = 0;
                    int g = 0;
                    int b = 0;
                    for (int dy = -1; dy <= 1; dy++) {
                        for (int dx = -1; dx <= 1; dx++) {
                            int nx = x + dx;
                            int ny = y + dy;
                            if (nx < 0 || ny < 0 || nx >= w || ny >= h || !known[ny * w + nx]) {
                                continue;
                            }
                            int c = px[ny * w + nx];
                            r += c >> 16 & 255;
                            g += c >> 8 & 255;
                            b += c & 255;
                            n++;
                        }
                    }
                    if (n > 0) {
                        next[i] = (r / n) << 16 | (g / n) << 8 | b / n;
                        nextKnown[i] = true;
                        any = true;
                    }
                }
            }
            px = next;
            known = nextKnown;
            if (!any) {
                break;
            }
        }
        return px;
    }

    private static int clamp(double v) {
        return Math.max(0, Math.min(255, (int) Math.round(v)));
    }
}
