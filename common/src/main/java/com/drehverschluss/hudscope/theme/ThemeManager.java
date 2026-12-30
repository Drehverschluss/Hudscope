package com.drehverschluss.hudscope.theme;

import com.drehverschluss.hudscope.Constants;
import com.drehverschluss.hudscope.config.ConfigValues;
import com.drehverschluss.hudscope.config.HudArea;
import com.drehverschluss.hudscope.config.HudscopeConfig;
import com.drehverschluss.hudscope.layout.HudLayers;
import com.drehverschluss.hudscope.layout.HudPart;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.platform.NativeImage;
import java.io.IOException;
import java.io.InputStream;
import java.io.Reader;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.BitSet;
import java.util.Collections;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Queue;
import java.util.Set;
import java.util.concurrent.ConcurrentLinkedQueue;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.metadata.MetadataSectionSerializer;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;

/**
 * Loads the themes and decides which one the HUD shows.
 * <p>
 * <b>Where:</b> built-in themes and themes of resource packs are found the same way, in {@code assets/<namespace>/hudscope_themes/<id>/}
 * with a {@code theme.json} and one PNG per graphic ({@link ThemePart}); the theme id is {@code <namespace>:<id>}. A file in a higher
 * resource pack replaces the one below, like any resource; so a pack can also replace a single graphic of a built-in theme.
 * <p>
 * <b>Checks</b> on every resource reload (start, F3+T): the {@code theme.json} must be readable JSON of a known {@code format} with
 * a {@code scale} from 1 to {@link #MAX_SCALE}, else the theme does not exist. Every graphic that is there must be a readable PNG at least as large as its place
 * (box), with the box inside it at its offset; the orb frame must leave the glass free above the claw zone and the groove free between
 * the angles of its {@code groove}. A graphic that fails is replaced by the one of the {@code fallback} theme ("Forge" if it names none),
 * with one warning in the log; a missing one too, without a warning. "Forge" itself has no fallback theme: if a resource pack replaces one
 * of its graphics with one that fails, the graphic of the next pack below is used, in the end the built-in one ({@link #graphic}).
 * Graphics drawn on top of each other ({@link ThemePart#GROUPS})
 * must have the same size and offset, else the whole group comes from the fallback theme. A graphic that covers what the code draws in
 * its box ({@link ThemePart#contentArea}) only gets a warning. Overlays (Cold Sweat) always come from the theme of their canvas, and only
 * from the same resource pack as the canvas picture (a pack that replaces only the belt of a theme gets no frost on it). Missing colours
 * come from the fallback theme like the graphics.
 * The warnings of the last load are kept per theme for {@code /hudscope themes} ({@link #report}).
 * <p>
 * <b>Scale:</b> a picture may have a higher resolution, s x s PNG pixels per GUI pixel. Its scale is the one of its
 * {@code <file>.png.mcmeta} ({@code { "hudscope": { "scale": 4 } }}, from the same pack as the PNG, like any texture metadata), else the
 * {@code scale} of the {@code theme.json} if the PNG comes from the same pack as it, else 1. All sizes, offsets and checks are in GUI
 * pixels, so a picture of scale s is exactly s times as large as one of scale 1; one whose size is not a whole multiple of s fails.
 * A pack can so replace a picture of a built-in theme with one of a higher resolution without its own {@code theme.json}. The
 * {@code .png.mcmeta} of an orb frame may also name ranges of the groove its ornaments cover on purpose ({@code "grooveCovered"}).
 * <p>
 * <b>Sprites:</b> instead of its own pictures of the armor shield a theme may name a sprite of the GUI atlas ({@code "sprites"} in the
 * {@code theme.json}, {@link #sprites}), e.g. the armor icon of the game. It is drawn from the atlas, so nothing of the game is copied, and
 * a resource pack that changes the sprite changes the HUD. A sprite that is missing counts like a missing picture, with a warning.
 * <p>
 * <b>Front and back:</b> {@code "layers"} says which part of the HUD lies in front of which ({@link #layers}, {@link HudLayers}); it belongs to
 * the pictures of the theme and never comes from a fallback theme. {@code "overhangFront"} puts what the divider or the selection has beyond
 * its place in front of the skill frames ({@link #overhangFront}); it goes with the pictures of the theme that has it.
 * <p>
 * <b>Animations:</b> {@code "animations"} lists what moves on the belt, the orb frames and the XP divider ({@link ThemeAnimation},
 * {@link #animations}). Like the overlays they come from the theme and the resource pack of the picture they lie on, else they are missing. An entry that fails a check
 * is left out with a warning, the rest of the theme stays.
 * <p>
 * <b>Which:</b> {@code theme.default}, or with {@code theme.byDimension} the theme of the current dimension in {@code theme.dimensions}.
 * An id that is not loaded shows "Forge", with one warning in the log and one yellow chat line per game.
 */
public final class ThemeManager {
    public static final ResourceLocation FORGE = ResourceLocation.fromNamespaceAndPath(Constants.MOD_ID, "forge");
    public static final String FOLDER = "hudscope_themes";
    public static final int FORMAT = 1;
    /** Highest scale of a picture (PNG pixels per GUI pixel). */
    public static final int MAX_SCALE = 8;
    /** The section {@code "hudscope"} of a {@code <file>.png.mcmeta}, read as it is. */
    private static final MetadataSectionSerializer<JsonObject> SECTION = new MetadataSectionSerializer<>() {
        @Override
        public String getMetadataSectionName() {
            return Constants.MOD_ID;
        }

        @Override
        public JsonObject fromJson(JsonObject json) {
            return json;
        }
    };
    /** Glass pixels this many rows or more below the middle of the orb are the claw zone; above it the glass must be free. */
    public static final int CLAW_ROWS = 5;
    /** In the area the code draws on, this many pixels in each corner may be covered (rivets, corner pieces). */
    private static final int CONTENT_CORNER = 3;

    /** Until the first resource reload: no graphics, the colours of 0.2.0. */
    private static final Theme NONE = new Theme(FORGE, "Forge", "", Map.of(), Map.of(), null, Map.of(), Theme.FORGE_GROOVE_FROM, Theme.FORGE_GROOVE_TO,
            ThemeColors.FORGE, Map.of(), Set.of(), Map.of(), List.of(), null, null);

    /** Loaded themes, "Forge" first. */
    private static volatile Map<ResourceLocation, Theme> themes = Map.of();
    private static int generation;
    private static Theme active = NONE;
    private static ConfigValues seenValues;
    private static int seenGeneration = -1;
    private static ResourceLocation seenDimension;
    private static boolean seenPreview;
    private static ResourceLocation dimension;
    /** The config screen just changed {@code theme.default}: show it also in a dimension with a theme of its own. */
    private static boolean previewDefault;
    private static final Set<ResourceLocation> WARNED = new HashSet<>();
    /** The same for themes a server sets: only the log, the player cannot change it. */
    private static final Set<ResourceLocation> WARNED_SERVER = new HashSet<>();
    /** Warnings given once per load (fallbacks that go nowhere or round in a circle). */
    private static final Set<String> ONCE = new HashSet<>();
    private static final Queue<Component> CHAT = new ConcurrentLinkedQueue<>();
    /** Every theme folder of the last load, loaded or not, with its warnings ({@code /hudscope themes}). */
    private static volatile Map<ResourceLocation, Found> found = Map.of();
    /** Warnings of the load that is running, per theme. */
    private static final Map<ResourceLocation, List<String>> MESSAGES = new LinkedHashMap<>();
    /** "Forge" first, then the built-in ones, then by id. */
    private static final Comparator<ResourceLocation> ORDER = Comparator.comparing((ResourceLocation id) -> !id.equals(FORGE))
            .thenComparing(id -> !id.getNamespace().equals(Constants.MOD_ID)).thenComparing(ResourceLocation::toString);

    /**
     * A theme folder of the last load.
     *
     * @param loaded   false: its {@code theme.json} failed, the theme does not exist
     * @param pack     the resource pack its {@code theme.json} comes from
     * @param messages the warnings of the last load, as in the log
     * @param scaled   its own pictures with a scale above 1
     * @param edges    its own orb frames with a scale above 1 and how liquid and groove meet them ({@link #soft}), e.g. "orb_frame.png: glass
     *                 and groove at the resolution of the picture"
     * @param sprites  sprites of the GUI atlas it uses, e.g. "armor_shield = minecraft:hud/armor_full, 27 x 27 (vanilla)"
     * @param layers   the parts it puts on a layer of its own, e.g. "shield -10"
     * @param front    the entries of its {@code overhangFront}
     * @param animations what moves on its pictures, e.g. "steam (16 frames, 1.6 s) on orb_frame"
     */
    public record Found(ResourceLocation id, String name, String author, String pack, boolean loaded, List<String> messages, List<Scaled> scaled,
            List<String> edges, List<String> sprites, List<String> layers, List<String> front, List<String> animations) {}

    /**
     * A picture of a theme with a scale above 1, for {@code /hudscope themes}.
     *
     * @param file    e.g. "belt.png", "overlays/orb_frame_frost.png"
     * @param pack    the resource pack it comes from if that is not the one of the theme.json, else ""
     * @param overlay a Cold Sweat overlay (only counted in the report)
     */
    public record Scaled(String file, int scale, String pack, boolean overlay) {
        @Override
        public String toString() {
            return file + " x" + scale + (pack.isEmpty() ? "" : " (" + pack + ")");
        }
    }

    /**
     * The pictures of a higher resolution in one line: the scale once if all have the same ("(x4)", else the range and each file with
     * its own), the pictures by name, the overlays only as a number.
     */
    private static MutableComponent scaledLine(List<Scaled> scaled) {
        int min = scaled.stream().mapToInt(Scaled::scale).min().orElse(1);
        int max = scaled.stream().mapToInt(Scaled::scale).max().orElse(1);
        List<String> files = new ArrayList<>();
        int overlays = 0;
        for (Scaled f : scaled) {
            if (f.overlay()) {
                overlays++;
            } else {
                files.add(f.file() + (min == max ? "" : " x" + f.scale()) + (f.pack().isEmpty() ? "" : " (" + f.pack() + ")"));
            }
        }
        MutableComponent list = Component.literal(String.join(", ", files));
        if (overlays > 0) {
            list.append(files.isEmpty() ? "" : ", ").append(overlays == 1 ? Component.translatable("message.hudscope.themes.overlay")
                    : Component.translatable("message.hudscope.themes.overlays", overlays));
        }
        return Component.translatable("message.hudscope.themes.scaled", min == max ? "x" + max : "x" + min + "-x" + max, list);
    }

    private ThemeManager() {}

    // ------------------------------------------------------------------------------------------------ which theme

    /** The theme the HUD shows now. */
    public static Theme active() {
        ConfigValues values = HudscopeConfig.values();
        if (values != seenValues || generation != seenGeneration || !Objects.equals(dimension, seenDimension) || previewDefault != seenPreview) {
            seenValues = values;
            seenGeneration = generation;
            seenDimension = dimension;
            seenPreview = previewDefault;
            Theme before = active;
            active = choose(values);
            if (before != NONE && !before.id().equals(active.id())) {
                Constants.LOG.info("Hudscope: theme {} ({}){}", active.id(), active.name(), dimension != null ? " in " + dimension : "");
            }
        }
        return active;
    }

    public static ThemeColors colors() {
        return active().colors();
    }

    /** A graphic of the active theme; null if not even "Forge" has it. */
    public static Graphic part(ThemePart part) {
        return active().part(part);
    }

    /** Decorations beyond the places of the graphics are drawn (config {@code theme.decorations}). */
    public static boolean decorations() {
        return HudscopeConfig.themeDecorations();
    }

    /** How far the belt (with or without the skill row) of the active theme reaches beyond its box; nothing without decorations. */
    public static Graphic.Edges beltEdges(boolean skillRow) {
        return edges(skillRow ? ThemePart.BELT : ThemePart.BELT_FLAT);
    }

    /** The same for the left orb frame (the right one is its mirror image). */
    public static Graphic.Edges orbEdges() {
        return edges(ThemePart.ORB_FRAME);
    }

    /** How far a graphic of the active theme reaches beyond its place; nothing without decorations. */
    public static Graphic.Edges edges(ThemePart part) {
        return decorations() ? active().edges(part) : Graphic.Edges.NONE;
    }

    private static Theme choose(ConfigValues values) {
        Map<ResourceLocation, Theme> loaded = themes;
        if (loaded.isEmpty()) {
            return NONE;
        }
        ResourceLocation wanted = values.get(HudscopeConfig.THEME_DEFAULT);
        if (!previewDefault && values.get(HudscopeConfig.THEME_BY_DIMENSION) && dimension != null) {
            ResourceLocation own = values.get(HudscopeConfig.THEME_DIMENSIONS).get(dimension);
            if (own != null) {
                wanted = own;
            }
        }
        Theme theme = loaded.get(wanted);
        if (theme != null) {
            return theme;
        }
        if (HudscopeConfig.locked(HudArea.THEME)) {
            if (WARNED_SERVER.add(wanted)) {
                Constants.LOG.warn("Hudscope: this server sets the theme {}, which is not loaded here (its resource pack is missing), showing Forge", wanted);
            }
        } else if (WARNED.add(wanted)) {
            Constants.LOG.warn("Hudscope config {}: the theme {} is not loaded (no folder assets/{}/{}/{}/ with a valid theme.json in the mod or a resource "
                    + "pack, see the warnings above), showing Forge", HudscopeConfig.SPEC.displayPath(), wanted, wanted.getNamespace(), FOLDER, wanted.getPath());
            CHAT.add(Component.translatable("message.hudscope.theme.unknown", wanted.toString()).withStyle(ChatFormatting.YELLOW));
        }
        return loaded.getOrDefault(FORGE, loaded.values().iterator().next());
    }

    /** Every client tick: the dimension of the world shown (null: none); a change switches the theme at once. Posts the chat lines. */
    public static void tick(ResourceLocation shownDimension) {
        dimension = shownDimension;
        Minecraft mc = Minecraft.getInstance();
        Component line;
        while (mc.player != null && (line = CHAT.poll()) != null) {
            // only in the own chat, nothing is sent
            mc.gui.getChat().addMessage(line);
        }
    }

    /** Config screen: true while the last theme setting changed was {@code theme.default}, false when the screen closes. */
    public static void previewDefault(boolean on) {
        previewDefault = on;
    }

    /** Loaded themes, "Forge" first, then by id. */
    public static Map<ResourceLocation, Theme> themes() {
        return themes;
    }

    /** The name to show for a theme id: its name, or the id if it is not loaded. */
    public static Component name(ResourceLocation id) {
        Theme theme = themes.get(id);
        return theme != null ? Component.translatableWithFallback(theme.name(), theme.name()) : Component.literal(id.toString());
    }

    /**
     * {@code /hudscope themes}: every theme folder of the last load with id, name, author and the pack its {@code theme.json} comes
     * from, and its warnings; the same lines go to the log.
     */
    public static List<Component> report() {
        List<Component> lines = new ArrayList<>();
        Map<ResourceLocation, Found> all = found;
        long count = all.values().stream().filter(Found::loaded).count();
        lines.add(Component.translatable("message.hudscope.themes.header", count, all.size()).withStyle(ChatFormatting.WHITE));
        for (Found f : all.values()) {
            Component pack = Component.literal(f.pack().isEmpty() ? "?" : f.pack());
            if (f.loaded()) {
                Component author = f.author().isEmpty() ? Component.translatable("message.hudscope.themes.noAuthor") : Component.literal(f.author());
                lines.add(Component.translatable("message.hudscope.themes.theme", f.id().toString(), name(f.id()), author, pack)
                        .withStyle(f.messages().isEmpty() ? ChatFormatting.GREEN : ChatFormatting.GOLD));
            } else {
                lines.add(Component.translatable("message.hudscope.themes.notLoaded", f.id().toString(), pack).withStyle(ChatFormatting.RED));
            }
            if (!f.scaled().isEmpty()) {
                lines.add(scaledLine(f.scaled()).withStyle(ChatFormatting.AQUA));
            }
            if (!f.edges().isEmpty()) {
                lines.add(Component.translatable("message.hudscope.themes.edges", String.join("; ", f.edges())).withStyle(ChatFormatting.AQUA));
            }
            if (!f.sprites().isEmpty()) {
                lines.add(Component.translatable("message.hudscope.themes.sprites", String.join("; ", f.sprites())).withStyle(ChatFormatting.AQUA));
            }
            if (!f.layers().isEmpty()) {
                lines.add(Component.translatable("message.hudscope.themes.layers", String.join(", ", f.layers())).withStyle(ChatFormatting.AQUA));
            }
            if (!f.front().isEmpty()) {
                lines.add(Component.translatable("message.hudscope.themes.front", String.join(", ", f.front())).withStyle(ChatFormatting.AQUA));
            }
            if (!f.animations().isEmpty()) {
                lines.add(Component.translatable("message.hudscope.themes.animations", String.join(", ", f.animations())).withStyle(ChatFormatting.AQUA));
            }
            if (f.messages().isEmpty()) {
                lines.add(Component.translatable("message.hudscope.themes.fine").withStyle(ChatFormatting.GRAY));
            }
            for (String message : f.messages()) {
                lines.add(Component.literal("  - " + message).withStyle(ChatFormatting.YELLOW));
            }
        }
        if (all.isEmpty()) {
            lines.add(Component.translatable("message.hudscope.themes.none").withStyle(ChatFormatting.RED));
        }
        for (Component line : lines) {
            Constants.LOG.info("Hudscope (/hudscope themes) {}", line.getString());
        }
        return lines;
    }

    // ------------------------------------------------------------------------------------------------ loading

    /** What one {@code theme.json} says, and the graphics of its own folder that passed the checks. */
    private static final class Raw {
        final ResourceLocation id;
        String name;
        String author = "";
        String pack = "";
        /** Scale of the pictures from the pack of the theme.json that have no scale of their own. */
        int scale = 1;
        /** Own pictures with a scale above 1, for the report. */
        final List<Scaled> scaled = new ArrayList<>();
        /** Own orb frames with a scale above 1: how liquid and groove meet them, for the report. */
        final List<String> edges = new ArrayList<>();
        /** The sprite for the armor shield from the theme.json; null: none. */
        ShieldSprite shieldSprite;
        /** The sprites used, for the report. */
        final List<String> sprites = new ArrayList<>();
        /** {@code "layers"} of the theme.json. */
        final Map<HudPart, Integer> layers = new EnumMap<>(HudPart.class);
        /** The names in {@code "overhangFront"}. */
        final Set<String> front = new LinkedHashSet<>();
        /** {@code "animations"} of the theme.json as it stands there. */
        final List<Moving> moving = new ArrayList<>();
        /** Those whose pictures passed the checks, in their order. */
        final Map<Moving, ThemeAnimation> read = new LinkedHashMap<>();
        /** The same with their clocks, by the picture they lie on. */
        final Map<ThemePart, List<ThemeAnimation>> animations = new EnumMap<>(ThemePart.class);
        final List<ThemeAnimation> rightAnimations = new ArrayList<>();
        /** The animations used, for the report. */
        final List<String> animated = new ArrayList<>();
        /** Who says how fast the animations with the same {@code "link"} run. */
        final Map<String, Moving> leaders = new LinkedHashMap<>();
        /** The decoded pictures of animations while the theme is read: one strip often serves several entries. */
        final Map<String, Pixels> strips = new LinkedHashMap<>();
        /** The orb frames while the theme is read, left and right: what an animation may cover because the frame already does. */
        final Pixels[] framePixels = new Pixels[2];
        /** The opaque GUI pixels of the orb frames, left and right. */
        final Cells[] frameCells = new Cells[2];
        /** {@code "grooveCovered"} of its orb frames: the left one, the right one. */
        final List<List<float[]>> grooveCovered = new ArrayList<>(List.of(List.of(), List.of()));
        /** Which GUI pixels of the belts and of the graphics on them are covered, for {@link #behindBelt}. */
        final Map<ThemePart, Mask> masks = new EnumMap<>(ThemePart.class);
        /** Offsets from the theme.json; null: none, the box is in the middle of the picture. */
        int[] belt;
        int[] beltFlat;
        int[] orbFrame;
        final Map<ThemePart, int[]> offsets = new EnumMap<>(ThemePart.class);
        String right;
        float grooveFrom = Theme.FORGE_GROOVE_FROM;
        float grooveTo = Theme.FORGE_GROOVE_TO;
        /** The colours the theme.json sets, null where it sets none ({@link ThemeColors#resolve}). */
        Integer[] colors = ThemeColors.read(null, new ArrayList<>());
        ResourceLocation fallback;
        final Map<ThemePart, Graphic> own = new EnumMap<>(ThemePart.class);
        final Map<ThemePart, Graphic> overlays = new EnumMap<>(ThemePart.class);
        final Map<ThemePart, Graphic> rightOverlays = new EnumMap<>(ThemePart.class);
        Graphic rightFrame;

        Raw(ResourceLocation id) {
            this.id = id;
            this.name = id.getPath();
        }

        /** The offset the theme.json gives; null: none. */
        int[] offset(ThemePart part) {
            return switch (part) {
                case BELT -> belt;
                case BELT_FLAT -> beltFlat != null ? beltFlat : belt;
                case ORB_FRAME -> orbFrame;
                default -> offsets.get(part);
            };
        }

        String file(String name) {
            return FOLDER + "/" + id.getPath() + "/" + name + ".png";
        }

        ResourceLocation location(String name) {
            return ResourceLocation.fromNamespaceAndPath(id.getNamespace(), file(name));
        }
    }

    /**
     * {@code "sprites": { "armor_shield": { "sprite": "minecraft:hud/armor_full", "width": 27, "height": 27, "x": -1, "y": 1, "toughTint": "#6B666F" } }}
     *
     * @param offset    where it starts in the place of the shield; null: in the middle
     * @param toughTint RGB, multiplied with the rows that show the toughness
     */
    private record ShieldSprite(ResourceLocation sprite, int width, int height, int[] offset, int toughTint) {}

    /**
     * One entry of {@code "animations"}, see {@link #animations}.
     *
     * @param where  the entry, for the log
     * @param number its place in the list, from 1
     * @param on     the file name of the picture it lies on: belt, belt_flat, orb_frame, the right orb frame or a divider
     * @param frames pictures of the strip; 1 for a pulse
     * @param speed  null: none
     * @param link   null: none
     * @param value  null: the pictures follow the time
     */
    private record Moving(String where, int number, String file, String on, int x, int y, int frames, ThemeAnimation.Pulse pulse, float from, float to, int time,
            int start, boolean mirror, boolean reverse, ThemeAnimation.Speed speed, String link, ThemeAnimation.Value value) {}

    /** A picture in its own pixels (only the alpha is looked at), and where it starts in its place, in GUI pixels. */
    private record Pixels(int[] argb, int w, int h, int scale, int x, int y) {
        /** The pixel under the middle of a pixel of another picture, given in GUI pixels of the place, is fully opaque. */
        boolean opaqueAt(double gx, double gy) {
            int px = (int) Math.floor((gx - x) * scale);
            int py = (int) Math.floor((gy - y) * scale);
            return px >= 0 && py >= 0 && px < w && py < h && argb[py * w + px] >>> 24 == 255;
        }
    }

    /** Resources reloaded (F3+T, start): reads every theme again. Never throws. */
    public static void reload(ResourceManager manager) {
        long start = System.nanoTime();
        Map<ResourceLocation, Raw> raws = new LinkedHashMap<>();
        Map<ResourceLocation, Found> folders = new LinkedHashMap<>();
        MESSAGES.clear();
        ONCE.clear();
        ScaledTexture.releaseAll();
        try {
            Map<ResourceLocation, Resource> files = manager.listResources(FOLDER, path -> path.getPath().endsWith("/theme.json"));
            List<ResourceLocation> sorted = new ArrayList<>(files.keySet());
            sorted.sort(Comparator.comparing(ResourceLocation::toString));
            for (ResourceLocation file : sorted) {
                Raw raw = readJson(file, files.get(file));
                ResourceLocation id = idOf(file);
                if (raw != null) {
                    raws.put(raw.id, raw);
                } else if (id != null) {
                    folders.put(id, new Found(id, id.getPath(), "", files.get(file).sourcePackId(), false, List.of(), List.of(), List.of(),
                            List.of(), List.of(), List.of(), List.of()));
                }
            }
            for (Raw raw : raws.values()) {
                readGraphics(manager, raw);
            }
        } catch (RuntimeException e) {
            Constants.LOG.error("Hudscope: loading the themes failed", e);
        }
        if (!raws.containsKey(FORGE)) {
            Constants.LOG.error("Hudscope: the built-in theme {} is missing, the HUD has no graphics", FORGE);
        }
        Map<ResourceLocation, Theme> loaded = new LinkedHashMap<>();
        List<ResourceLocation> order = new ArrayList<>(raws.keySet());
        order.sort(ORDER);
        for (ResourceLocation id : order) {
            try {
                loaded.put(id, resolve(raws.get(id), raws));
            } catch (RuntimeException e) {
                warn(id, "cannot be put together (" + e + "), the theme is not loaded");
                Constants.LOG.warn("Hudscope theme {}: cannot be put together", id, e);
            }
        }
        for (ResourceLocation id : order) {
            Raw raw = raws.get(id);
            folders.put(id, new Found(id, raw.name, raw.author, raw.pack, loaded.containsKey(id), List.of(), List.copyOf(raw.scaled), List.copyOf(raw.edges),
                    List.copyOf(raw.sprites), raw.layers.entrySet().stream().map(e -> e.getKey().key() + " " + HudLayers.show(e.getValue())).toList(),
                    List.copyOf(raw.front), List.copyOf(raw.animated)));
        }
        List<ResourceLocation> ids = new ArrayList<>(folders.keySet());
        ids.sort(ORDER);
        Map<ResourceLocation, Found> report = new LinkedHashMap<>();
        for (ResourceLocation id : ids) {
            Found f = folders.get(id);
            report.put(id, new Found(f.id(), f.name(), f.author(), f.pack(), f.loaded(), List.copyOf(MESSAGES.getOrDefault(id, List.of())), f.scaled(),
                    f.edges(), f.sprites(), f.layers(), f.front(), f.animations()));
        }
        MESSAGES.clear();
        found = Collections.unmodifiableMap(report);
        themes = Collections.unmodifiableMap(loaded);
        generation++;
        Constants.LOG.info("Hudscope: {} theme(s) loaded in {} ms: {}", loaded.size(), (System.nanoTime() - start) / 1_000_000,
                String.join(", ", loaded.values().stream().map(t -> t.id() + " (" + t.name() + ")").toList()));
    }

    private static void warn(ResourceLocation theme, String what) {
        Constants.LOG.warn("Hudscope theme {}: {}", theme, what);
        MESSAGES.computeIfAbsent(theme, id -> new ArrayList<>()).add(what);
    }

    /** The theme id of a {@code theme.json}; null if it is not directly in a theme folder. */
    private static ResourceLocation idOf(ResourceLocation file) {
        String path = file.getPath();
        String folder = path.substring(FOLDER.length() + 1, path.length() - "/theme.json".length());
        return folder.isEmpty() || folder.contains("/") || !ResourceLocation.isValidPath(folder) ? null
                : ResourceLocation.fromNamespaceAndPath(file.getNamespace(), folder);
    }

    /** null: the theme does not exist (warning in the log). */
    private static Raw readJson(ResourceLocation file, Resource resource) {
        ResourceLocation id = idOf(file);
        if (id == null) {
            Constants.LOG.warn("Hudscope: {} is not in a folder assets/<namespace>/{}/<id>/ directly, ignored", file, FOLDER);
            return null;
        }
        Raw raw = new Raw(id);
        raw.pack = resource.sourcePackId();
        JsonObject json;
        try (Reader reader = resource.openAsReader()) {
            JsonElement element = JsonParser.parseReader(reader);
            if (!element.isJsonObject()) {
                warn(raw.id, "theme.json is not a JSON object, the theme is not loaded");
                return null;
            }
            json = element.getAsJsonObject();
        } catch (Exception e) {
            warn(raw.id, "theme.json cannot be read (" + e.getMessage() + "), the theme is not loaded");
            return null;
        }
        List<String> problems = new ArrayList<>();
        Integer format = integer(json.get("format"));
        if (format == null || format != FORMAT) {
            warn(raw.id, "theme.json has \"format\": " + json.get("format") + ", this Hudscope knows only " + FORMAT + "; the theme is not loaded");
            return null;
        }
        if (json.has("scale")) {
            Integer scale = integer(json.get("scale"));
            if (scale == null || scale < 1 || scale > MAX_SCALE) {
                warn(raw.id, "theme.json has \"scale\": " + json.get("scale") + ", which must be a whole number from 1 to " + MAX_SCALE + "; the theme is not loaded");
                return null;
            }
            raw.scale = scale;
        }
        raw.name = string(json, "name", raw.id.getPath(), problems);
        raw.author = string(json, "author", "", problems);
        raw.belt = offset(json, "belt", null, problems, XY);
        raw.beltFlat = json.has("beltFlat") ? offset(json, "beltFlat", raw.belt, problems, XY) : null;
        raw.orbFrame = offset(json, "orbFrame", null, problems, XY_RIGHT);
        if (json.has("orbFrame") && json.get("orbFrame").isJsonObject() && json.getAsJsonObject("orbFrame").has("right")) {
            String right = string(json.getAsJsonObject("orbFrame"), "right", "mirror", problems);
            raw.right = right.equals("mirror") ? null : right.endsWith(".png") ? right.substring(0, right.length() - 4) : right;
            if (raw.right != null && !ResourceLocation.isValidPath(raw.right)) {
                problems.add("orbFrame.right = \"" + right + "\" is neither \"mirror\" nor a file name, using the mirror image");
                raw.right = null;
            }
        }
        if (json.has("offsets")) {
            offsets(json.get("offsets"), raw, problems);
        }
        if (json.has("sprites")) {
            sprites(json.get("sprites"), raw, problems);
        }
        if (json.has("layers")) {
            layers(json.get("layers"), raw, problems);
        }
        if (json.has("overhangFront")) {
            overhangFront(json.get("overhangFront"), raw, problems);
        }
        if (json.has("animations")) {
            animations(json.get("animations"), raw, problems);
        }
        if (json.has("groove")) {
            JsonElement groove = json.get("groove");
            Double from = groove.isJsonObject() ? number(groove.getAsJsonObject().get("from")) : null;
            Double to = groove.isJsonObject() ? number(groove.getAsJsonObject().get("to")) : null;
            if (groove.isJsonObject()) {
                unknownKeys("groove", groove.getAsJsonObject(), List.of("from", "to"), problems);
            }
            if (from == null || to == null || from < 0 || to > 180 || from >= to) {
                problems.add("\"groove\": " + groove + " needs \"from\" and \"to\" in degrees, 0 <= from < to <= 180; using 55 to 175");
            } else {
                raw.grooveFrom = from.floatValue();
                raw.grooveTo = to.floatValue();
            }
        }
        raw.colors = ThemeColors.read(json.get("colors"), problems);
        if (json.has("fallback")) {
            ResourceLocation fallback = ResourceLocation.tryParse(string(json, "fallback", FORGE.toString(), problems));
            if (fallback == null) {
                problems.add("\"fallback\": " + json.get("fallback") + " is not a theme id, using " + FORGE);
            } else {
                raw.fallback = fallback;
            }
        }
        Set<String> unknown = new LinkedHashSet<>(json.keySet());
        unknown.removeAll(List.of("format", "name", "author", "scale", "belt", "beltFlat", "orbFrame", "offsets", "sprites", "layers", "overhangFront", "animations", "groove",
                "colors", "fallback", "_comment"));
        if (!unknown.isEmpty()) {
            problems.add("unknown keys " + unknown);
        }
        problems.forEach(p -> warn(raw.id, "theme.json: " + p));
        return raw;
    }

    /** {@code "offsets": { "castbar": { "x": -4, "y": -6 }, ... }}: keys are the file names of the graphics (not belt and orb frame). */
    private static void offsets(JsonElement offsets, Raw raw, List<String> problems) {
        if (!offsets.isJsonObject()) {
            problems.add("\"offsets\": " + offsets + " needs an object with one graphic per key, e.g. \"castbar\": { \"x\": -4, \"y\": -6 }");
            return;
        }
        JsonObject object = offsets.getAsJsonObject();
        for (String key : object.keySet()) {
            ThemePart part = ThemePart.byFile(key.endsWith(".png") ? key.substring(0, key.length() - 4) : key);
            if (part == null || part.kind() == ThemePart.Kind.OVERLAY) {
                problems.add("\"offsets\" has \"" + key + "\", which is no graphic of a theme; ignored");
            } else if (part.kind() == ThemePart.Kind.CANVAS) {
                problems.add("\"offsets\" has \"" + key + "\": belt, flat belt and orb frame take their offset from \"belt\", \"beltFlat\" and \"orbFrame\"; ignored");
            } else {
                int[] offset = offset(object, key, null, problems, XY);
                if (offset != null) {
                    raw.offsets.put(part, offset);
                }
            }
        }
    }

    /**
     * {@code "layers": { "shield": -10 }}: whole numbers by the names of the parts in the layout ({@link HudPart#key}), a higher one is further in
     * front. A wrong entry is ignored with a warning.
     */
    private static void layers(JsonElement layers, Raw raw, List<String> problems) {
        if (!layers.isJsonObject()) {
            problems.add("\"layers\": " + layers + " needs an object with one part of the HUD per key, e.g. \"shield\": -10");
            return;
        }
        for (Map.Entry<String, JsonElement> e : layers.getAsJsonObject().entrySet()) {
            if (e.getKey().equals("_comment")) {
                continue;
            }
            HudPart part = HudPart.byKey(e.getKey());
            Integer layer = integer(e.getValue());
            if (part == null) {
                problems.add("\"layers\" has \"" + e.getKey() + "\", which is no part of the HUD (known: "
                        + String.join(", ", Arrays.stream(HudPart.values()).map(HudPart::key).toList()) + "); ignored");
            } else if (layer == null || Math.abs(layer) > HudLayers.LIMIT) {
                problems.add("layers." + part.key() + " = " + e.getValue() + " is no whole number from -" + HudLayers.LIMIT + " to " + HudLayers.LIMIT + "; ignored");
            } else {
                raw.layers.put(part, layer);
            }
        }
    }

    /** What {@code "overhangFront"} may name, with the graphics it stands for. */
    private static final Map<String, List<ThemePart>> FRONT = Map.of(
            "xp_divider", List.of(ThemePart.XP_DIVIDER_ENGRAVED, ThemePart.XP_DIVIDER_BRONZE, ThemePart.XP_DIVIDER_PLAIN),
            "hotbar_selection", List.of(ThemePart.HOTBAR_SELECTION));

    /** {@code "overhangFront": ["xp_divider"]}; other names are ignored with a warning. */
    private static void overhangFront(JsonElement front, Raw raw, List<String> problems) {
        String known = String.join(", ", FRONT.keySet().stream().sorted(Comparator.reverseOrder()).toList());
        if (!front.isJsonArray()) {
            problems.add("\"overhangFront\": " + front + " needs a list of names (known: " + known + ")");
            return;
        }
        for (JsonElement e : front.getAsJsonArray()) {
            String name = e.isJsonPrimitive() ? e.getAsString() : "";
            if (FRONT.containsKey(name)) {
                raw.front.add(name);
            } else {
                problems.add("\"overhangFront\" has " + e + ", which cannot be in front (known: " + known + "); ignored");
            }
        }
    }

    private static final List<String> STRIP_KEYS = List.of("file", "on", "x", "y", "frames", "time", "start", "mirror", "reverse", "speed", "link");
    private static final List<String> PULSE_KEYS = List.of("file", "on", "x", "y", "pulse", "from", "to", "time", "start", "mirror", "speed", "link");
    /** A strip that shows a value: no time, so nothing that needs one. */
    private static final List<String> VALUE_KEYS = List.of("file", "on", "x", "y", "frames", "mirror", "value");
    private static final List<String> SPEED_KEYS = List.of("by", "still", "sneak", "walk", "sprint", "wobble");
    private static final ThemePart[] DIVIDERS = {ThemePart.XP_DIVIDER_ENGRAVED, ThemePart.XP_DIVIDER_BRONZE, ThemePart.XP_DIVIDER_PLAIN};
    /** How far from the place of its picture an animation may start, in GUI pixels. */
    private static final int MAX_ANIMATION_OFFSET = 512;
    /** Longest loop of an animation, and its latest start, in ms. */
    private static final int MAX_ANIMATION_TIME = 600_000;

    /**
     * {@code "animations"}: a list of entries like
     * {@code { "file": "steam", "on": "orb_frame", "x": 20, "y": -44, "frames": 16, "time": 1600 }} (a strip of pictures, one below the other) or
     * {@code { "file": "glow", "on": "belt", "x": 4, "y": 30, "pulse": "flicker", "from": 0.6, "to": 1.0, "time": 3200 }} (one picture whose
     * opacity changes, "wave" or "flicker"). {@code x} and {@code y} count from the place of the picture it lies on, {@code start} delays it and
     * {@code mirror} flips the picture, {@code reverse} lets a strip run backwards. {@code "speed"} ({@link #speed}) changes how fast it runs,
     * {@code "link"} names entries that share one clock, {@code "value"} ({@link #value}) picks the picture of a strip by a value of the game
     * instead of the time. An entry that is wrong is left out with a warning; the pictures are checked in {@link #readAnimation}.
     */
    private static void animations(JsonElement list, Raw raw, List<String> problems) {
        if (!list.isJsonArray()) {
            problems.add("\"animations\": " + list + " needs a list of entries, e.g. { \"file\": \"steam\", \"on\": \"orb_frame\", \"x\": 20, \"y\": -44, "
                    + "\"frames\": 16, \"time\": 1600 }");
            return;
        }
        int number = 0;
        for (JsonElement element : list.getAsJsonArray()) {
            number++;
            String where = "animation " + number;
            if (!element.isJsonObject()) {
                problems.add(where + ": " + element + " needs an object with \"file\", \"on\", \"x\", \"y\", \"time\" and \"frames\" or \"pulse\"; left out");
                continue;
            }
            JsonObject e = element.getAsJsonObject();
            String file = string(e, "file", "", problems);
            file = file.endsWith(".png") ? file.substring(0, file.length() - 4) : file;
            if (!file.isEmpty()) {
                where += " (" + file + ")";
            }
            Moving moving = moving(e, where, number, file, raw, problems);
            if (moving == null) {
                continue;
            }
            raw.moving.add(moving);
            if (moving.link != null && moving.speed != null) {
                Moving leader = raw.leaders.putIfAbsent(moving.link, moving);
                if (leader != null && !leader.speed.equals(moving.speed)) {
                    problems.add(where + ": \"link\" \"" + moving.link + "\" already has the \"speed\" of " + leader.where + "; this one is not used");
                }
            }
        }
    }

    /** One entry; null: wrong, the reason is in the problems. */
    private static Moving moving(JsonObject e, String where, int number, String file, Raw raw, List<String> problems) {
        boolean strip = e.has("frames");
        boolean valued = strip && e.has("value");
        if (strip == e.has("pulse")) {
            problems.add(where + " needs either \"frames\" or \"pulse\"" + (strip ? ", not both" : "") + "; left out");
            return null;
        }
        unknownKeys(where, e, valued ? VALUE_KEYS : strip ? STRIP_KEYS : PULSE_KEYS, problems);
        if (file.isEmpty() || !ResourceLocation.isValidPath(file)) {
            problems.add(where + ": \"file\": " + e.get("file") + " is no file name of a picture in the theme folder; left out");
            return null;
        }
        List<String> canvases = new ArrayList<>(List.of(ThemePart.BELT.file(), ThemePart.BELT_FLAT.file(), ThemePart.ORB_FRAME.file()));
        if (raw.right != null) {
            canvases.add(raw.right);
        }
        for (ThemePart divider : DIVIDERS) {
            canvases.add(divider.file());
        }
        String on = string(e, "on", "", problems);
        if (!canvases.contains(on)) {
            problems.add(where + ": \"on\": " + e.get("on") + " is no picture an animation can lie on (known: " + String.join(", ", canvases)
                    + (raw.right == null ? "; the right orb shows those of orb_frame mirrored" : "") + "); left out");
            return null;
        }
        Integer x = integer(e.get("x"));
        Integer y = integer(e.get("y"));
        if (x == null || y == null || Math.abs(x) > MAX_ANIMATION_OFFSET || Math.abs(y) > MAX_ANIMATION_OFFSET) {
            problems.add(where + " needs \"x\" and \"y\" in whole GUI pixels from -" + MAX_ANIMATION_OFFSET + " to " + MAX_ANIMATION_OFFSET + ", from the place of " + on
                    + " on; left out");
            return null;
        }
        int frames = 1;
        ThemeAnimation.Pulse pulse = null;
        float from = 0f;
        float to = 1f;
        if (strip) {
            Integer count = integer(e.get("frames"));
            if (count == null || count < 2 || count > ThemeAnimation.MAX_FRAMES) {
                problems.add(where + ": \"frames\": " + e.get("frames") + " must be a whole number from 2 to " + ThemeAnimation.MAX_FRAMES + "; left out");
                return null;
            }
            frames = count;
        } else {
            JsonElement kind = e.get("pulse");
            pulse = ThemeAnimation.Pulse.byName(kind.isJsonPrimitive() ? kind.getAsString() : "");
            if (pulse == null) {
                problems.add(where + ": \"pulse\": " + kind + " must be \"wave\" or \"flicker\"; left out");
                return null;
            }
            Double low = e.has("from") ? number(e.get("from")) : Double.valueOf(0);
            Double high = e.has("to") ? number(e.get("to")) : Double.valueOf(1);
            if (low == null || high == null || low < 0 || high > 1 || low > high) {
                problems.add(where + ": \"from\" " + (e.has("from") ? e.get("from") : "0") + " and \"to\" " + (e.has("to") ? e.get("to") : "1") + " must be opacities with 0 <= from <= to <= 1; left out");
                return null;
            }
            from = low.floatValue();
            to = high.floatValue();
        }
        ThemeAnimation.Value value = valued ? value(e.get("value"), where, problems) : null;
        if (valued) {
            return value == null ? null : new Moving(where, number, file, on, x, y, frames, null, from, to, 0, 0, flag(e, "mirror", where, "not mirrored", problems), false,
                    null, null, value);
        }
        Integer time = integer(e.get("time"));
        int shortest = strip ? frames * ThemeAnimation.MIN_FRAME_TIME : ThemeAnimation.MIN_PULSE_TIME;
        if (time == null || time < shortest || time > MAX_ANIMATION_TIME) {
            problems.add(where + ": \"time\": " + e.get("time") + " must be the ms of one loop, from " + shortest + (strip ? " (" + frames + " frames of at least "
                    + ThemeAnimation.MIN_FRAME_TIME + " ms)" : "") + " to " + MAX_ANIMATION_TIME + "; left out");
            return null;
        }
        Integer start = e.has("start") ? integer(e.get("start")) : Integer.valueOf(0);
        if (start == null || start < 0 || start > MAX_ANIMATION_TIME) {
            problems.add(where + ": \"start\": " + e.get("start") + " must be whole ms from 0 to " + MAX_ANIMATION_TIME + "; starting at 0");
            start = 0;
        }
        String link = null;
        if (e.has("link")) {
            JsonElement l = e.get("link");
            if (l.isJsonPrimitive() && !l.getAsString().isBlank()) {
                link = l.getAsString();
            } else {
                problems.add(where + ": \"link\": " + l + " must be a name; it runs alone");
            }
        }
        return new Moving(where, number, file, on, x, y, frames, pulse, from, to, time, start, flag(e, "mirror", where, "not mirrored", problems),
                strip && flag(e, "reverse", where, "not reversed", problems), e.has("speed") ? speed(e.get("speed"), where, problems) : null, link, null);
    }

    /** true or false; anything else is false with a warning. */
    private static boolean flag(JsonObject e, String key, String where, String instead, List<String> problems) {
        JsonElement m = e.get(key);
        if (m == null) {
            return false;
        }
        if (m.isJsonPrimitive() && m.getAsJsonPrimitive().isBoolean()) {
            return m.getAsBoolean();
        }
        problems.add(where + ": \"" + key + "\": " + m + " must be true or false; " + instead);
        return false;
    }

    /**
     * {@code "speed": { "by": "movement", "still": 0.6, "sneak": 0.8, "walk": 1.0, "sprint": 2.0, "wobble": 0.2 }}: factors on the speed that
     * {@code time} gives, and how much it calmly changes by itself. Everything may be left out. What is wrong is not used, with a warning; the
     * animation runs anyway.
     */
    private static ThemeAnimation.Speed speed(JsonElement element, String where, List<String> problems) {
        if (!element.isJsonObject()) {
            problems.add(where + ": \"speed\": " + element + " needs an object, e.g. { \"by\": \"movement\", \"still\": 0.6, \"sprint\": 2.0 }; it runs steadily");
            return null;
        }
        JsonObject s = element.getAsJsonObject();
        unknownKeys(where + " speed", s, SPEED_KEYS, problems);
        boolean movement = false;
        if (s.has("by")) {
            movement = s.get("by").isJsonPrimitive() && s.get("by").getAsString().equals("movement");
            if (!movement) {
                problems.add(where + ": \"speed\" by " + s.get("by") + " is not known (known: movement); its speed does not change by it");
            }
        }
        return new ThemeAnimation.Speed(movement, factor(s, "still", ThemeAnimation.Speed.STILL, ThemeAnimation.Speed.MAX, where, problems),
                factor(s, "sneak", ThemeAnimation.Speed.SNEAK, ThemeAnimation.Speed.MAX, where, problems),
                factor(s, "walk", ThemeAnimation.Speed.WALK, ThemeAnimation.Speed.MAX, where, problems),
                factor(s, "sprint", ThemeAnimation.Speed.SPRINT, ThemeAnimation.Speed.MAX, where, problems),
                factor(s, "wobble", 0f, ThemeAnimation.Speed.MAX_WOBBLE, where, problems));
    }

    private static float factor(JsonObject s, String key, float otherwise, float max, String where, List<String> problems) {
        if (!s.has(key)) {
            return otherwise;
        }
        Double number = number(s.get(key));
        if (number == null || number < 0 || number > max) {
            problems.add(where + ": \"speed\" " + key + " " + s.get(key) + " must be a number from 0 to " + ThemeAnimation.show(max) + "; using " + ThemeAnimation.show(otherwise));
            return otherwise;
        }
        return number.floatValue();
    }

    /**
     * {@code "value": { "by": "temperature", "from": -150, "to": 150, "shake": { "below": -100, "above": 100 } }}: the first picture at
     * {@code from}, the last one at {@code to}; from {@code below} down and from {@code above} up the picture shakes. null: wrong, left out. A value
     * this version does not know counts as missing (the picture in the middle), so a theme for a later version still looks right.
     */
    private static ThemeAnimation.Value value(JsonElement element, String where, List<String> problems) {
        JsonObject v = element.isJsonObject() ? element.getAsJsonObject() : new JsonObject();
        Double from = number(v.get("from"));
        Double to = number(v.get("to"));
        if (from == null || to == null || from.floatValue() == to.floatValue()) {
            problems.add(where + ": \"value\": " + element + " needs \"by\" and two different numbers \"from\" (first picture) and \"to\" (last picture); left out");
            return null;
        }
        unknownKeys(where + " value", v, List.of("by", "from", "to", "shake"), problems);
        ThemeAnimation.Source source = v.has("by") && v.get("by").isJsonPrimitive() ? ThemeAnimation.Source.byName(v.get("by").getAsString()) : null;
        if (source == null) {
            problems.add(where + ": \"value\" by " + v.get("by") + " is not known (known: " + String.join(", ", Arrays.stream(ThemeAnimation.Source.values())
                    .map(ThemeAnimation.Source::key).toList()) + "); it shows the picture in the middle");
        }
        Double below = null;
        Double above = null;
        if (v.has("shake")) {
            JsonObject s = v.get("shake").isJsonObject() ? v.get("shake").getAsJsonObject() : new JsonObject();
            unknownKeys(where + " shake", s, List.of("below", "above"), problems);
            below = number(s.get("below"));
            above = number(s.get("above"));
            if (below == null && above == null || s.has("below") && below == null || s.has("above") && above == null) {
                problems.add(where + ": \"shake\": " + v.get("shake") + " needs a number \"below\" or \"above\" or both; "
                        + (below == null && above == null ? "it does not shake" : "the other one is not used"));
            }
        }
        return new ThemeAnimation.Value(source, from.floatValue(), to.floatValue(), below != null ? below.floatValue() : null, above != null ? above.floatValue() : null);
    }

    /** Largest side of a sprite in GUI pixels. */
    private static final int MAX_SPRITE = 64;
    /** Multiplied with the sprite for the toughness if the theme.json names no {@code toughTint}. */
    private static final int TOUGH_TINT = 0x6B666F;
    private static final List<String> SPRITE_KEYS = List.of("sprite", "width", "height", "x", "y", "toughTint");

    /**
     * {@code "sprites"}: sprites of the GUI atlas instead of own pictures. Only the armor shield can be one; its entry stands for both
     * graphics, the toughness is the same sprite multiplied with {@code toughTint}.
     */
    private static void sprites(JsonElement sprites, Raw raw, List<String> problems) {
        String shield = ThemePart.ARMOR_SHIELD.file();
        if (!sprites.isJsonObject()) {
            problems.add("\"sprites\": " + sprites + " needs an object, e.g. \"" + shield + "\": { \"sprite\": \"minecraft:hud/armor_full\", \"width\": 27, \"height\": 27 }");
            return;
        }
        JsonObject object = sprites.getAsJsonObject();
        unknownKeys("sprites", object, List.of(shield), problems);
        JsonElement entry = object.get(shield);
        if (entry == null) {
            return;
        }
        String where = "sprites." + shield;
        if (!entry.isJsonObject()) {
            problems.add("\"" + where + "\": " + entry + " needs an object with \"sprite\", \"width\" and \"height\"; ignored");
            return;
        }
        JsonObject e = entry.getAsJsonObject();
        unknownKeys(where, e, SPRITE_KEYS, problems);
        String name = string(e, "sprite", "", problems);
        ResourceLocation id = name.isEmpty() ? null : ResourceLocation.tryParse(name);
        Integer width = integer(e.get("width"));
        Integer height = integer(e.get("height"));
        if (id == null || width == null || height == null || width < 1 || height < 1 || width > MAX_SPRITE || height > MAX_SPRITE) {
            problems.add("\"" + where + "\": " + entry + " needs \"sprite\" (the id of a GUI sprite) and \"width\" and \"height\" in whole GUI pixels from 1 to "
                    + MAX_SPRITE + "; ignored");
            return;
        }
        int[] offset = null;
        if (e.has("x") || e.has("y")) {
            Integer x = e.has("x") ? integer(e.get("x")) : Integer.valueOf(middle(width, ThemePart.ARMOR_SHIELD.width()));
            Integer y = e.has("y") ? integer(e.get("y")) : Integer.valueOf(middle(height, ThemePart.ARMOR_SHIELD.height()));
            if (x == null || y == null || Math.abs(x) > MAX_SPRITE || Math.abs(y) > MAX_SPRITE) {
                problems.add("\"" + where + "\": \"x\" and \"y\" must be whole numbers from -" + MAX_SPRITE + " to " + MAX_SPRITE + "; the sprite is in the middle");
            } else {
                offset = new int[] {x, y};
            }
        }
        int tint = TOUGH_TINT;
        if (e.has("toughTint")) {
            Integer color = ThemeColors.parse(e.get("toughTint"));
            if (color == null) {
                problems.add(where + ".toughTint = " + e.get("toughTint") + " is not a colour (#RRGGBB)");
            } else {
                tint = color & 0xFFFFFF;
            }
        }
        raw.shieldSprite = new ShieldSprite(id, width, height, offset, tint);
    }

    /** Where something starts that is in the middle of its place. */
    private static int middle(int size, int place) {
        return -((size - place) / 2);
    }

    private static Integer integer(JsonElement e) {
        Double d = number(e);
        return d != null && d == Math.rint(d) ? d.intValue() : null;
    }

    private static Double number(JsonElement e) {
        try {
            return e != null && e.isJsonPrimitive() && e.getAsJsonPrimitive().isNumber() ? e.getAsDouble() : null;
        } catch (NumberFormatException x) {
            return null;
        }
    }

    private static String string(JsonObject json, String key, String otherwise, List<String> problems) {
        JsonElement e = json.get(key);
        if (e == null) {
            return otherwise;
        }
        if (e.isJsonPrimitive() && e.getAsJsonPrimitive().isString()) {
            return e.getAsString();
        }
        problems.add("\"" + key + "\": " + e + " is not a text");
        return otherwise;
    }

    private static final List<String> XY = List.of("x", "y");
    private static final List<String> XY_RIGHT = List.of("x", "y", "right");

    /** A warning for keys of an object in the theme.json that Hudscope does not know (typing errors); the theme loads anyway. */
    private static void unknownKeys(String where, JsonObject object, List<String> known, List<String> problems) {
        Set<String> unknown = new LinkedHashSet<>(object.keySet());
        known.forEach(unknown::remove);
        unknown.remove("_comment");
        if (!unknown.isEmpty()) {
            problems.add("\"" + where + "\" has unknown keys " + unknown + " (known: " + String.join(", ", known) + ")");
        }
    }

    /** {@code { "x": -4, "y": -6 }}: where the picture starts, from the corner of the place (0 or less). */
    private static int[] offset(JsonObject json, String key, int[] otherwise, List<String> problems, List<String> known) {
        JsonElement e = json.get(key);
        if (e == null) {
            return otherwise;
        }
        if (e.isJsonObject()) {
            unknownKeys(key, e.getAsJsonObject(), known, problems);
        }
        Integer x = e.isJsonObject() ? integer(e.getAsJsonObject().get("x")) : null;
        Integer y = e.isJsonObject() ? integer(e.getAsJsonObject().get("y")) : null;
        if (!e.isJsonObject() || e.getAsJsonObject().has("x") && x == null || e.getAsJsonObject().has("y") && y == null) {
            problems.add("\"" + key + "\": " + e + " needs whole numbers \"x\" and \"y\"");
            return otherwise;
        }
        return new int[] {x != null ? x : 0, y != null ? y : 0};
    }

    // ------------------------------------------------------------------------------------------------ graphics

    private static void readGraphics(ResourceManager manager, Raw raw) {
        for (ThemePart part : ThemePart.values()) {
            if (part.kind() != ThemePart.Kind.OVERLAY) {
                Graphic g = graphic(manager, raw, part, part.file(), false);
                if (g != null) {
                    raw.own.put(part, g);
                }
            }
        }
        if (raw.shieldSprite != null) {
            shieldSprite(manager, raw);
        }
        for (ThemePart part : raw.offsets.keySet()) {
            if (manager.getResource(raw.location(part.file())).isEmpty()) {
                warn(raw.id, "theme.json: \"offsets\" has \"" + part.file() + "\", but the theme has no " + part.file() + ".png; that offset is not used");
            }
        }
        for (String name : raw.front) {
            if (FRONT.get(name).stream().noneMatch(raw.own::containsKey)) {
                warn(raw.id, "theme.json: \"overhangFront\" has \"" + name + "\", but the theme has no picture of its own for it; that entry is not used");
            }
        }
        for (ThemePart part : ThemePart.values()) {
            Graphic canvas = raw.own.get(part.base());
            if (part.kind() == ThemePart.Kind.OVERLAY && canvas != null) {
                Graphic g = overlay(manager, raw, part, part.file(), canvas);
                if (g != null) {
                    raw.overlays.put(part, g);
                }
            }
        }
        if (raw.right != null && raw.own.containsKey(ThemePart.ORB_FRAME)) {
            raw.rightFrame = graphic(manager, raw, ThemePart.ORB_FRAME, raw.right, true);
            if (raw.rightFrame != null) {
                for (ThemePart part : ThemePart.FRAME_OVERLAYS) {
                    String file = "overlays/" + raw.right + part.file().substring("overlays/orb_frame".length());
                    Graphic g = overlay(manager, raw, part, file, raw.rightFrame);
                    if (g != null) {
                        raw.rightOverlays.put(part, g);
                    }
                }
            }
        }
        for (Moving moving : raw.moving) {
            readAnimation(manager, raw, moving);
        }
        clocks(raw);
        raw.strips.clear();
        Arrays.fill(raw.framePixels, null);
    }

    /**
     * Gives the animations with a {@code "speed"} or a {@code "link"} their clocks. No picture may be shown for less than
     * {@link ThemeAnimation#MIN_FRAME_TIME}: the entry of a link that reaches that first limits all of them.
     */
    private static void clocks(Raw raw) {
        Map<String, Float> limits = new LinkedHashMap<>();
        Map<String, Moving> first = new LinkedHashMap<>();
        raw.read.forEach((moving, a) -> {
            String key = clockKey(raw, moving);
            if (key != null && (!limits.containsKey(key) || a.limit() < limits.get(key))) {
                limits.put(key, a.limit());
                first.put(key, moving);
            }
        });
        Map<String, ThemeAnimation.Clock> clocks = new LinkedHashMap<>();
        first.forEach((key, moving) -> {
            ThemeAnimation.Speed speed = speedOf(raw, moving);
            float limit = limits.get(key);
            if (speed.fastest() > limit) {
                warn(raw.id, "theme.json: " + moving.where + ": at speed " + ThemeAnimation.show(speed.fastest()) + " " + (moving.pulse != null ? "its loop would take less than "
                        + ThemeAnimation.MIN_PULSE_TIME : "its pictures would change faster than every " + ThemeAnimation.MIN_FRAME_TIME) + " ms; it runs at most at "
                        + ThemeAnimation.show(Math.round(limit * 100f) / 100f));
            }
            clocks.put(key, new ThemeAnimation.Clock(key, speed, limit));
        });
        raw.read.forEach((moving, a) -> {
            ThemePart part = ThemePart.byFile(moving.on);
            boolean right = part == null;
            ThemeAnimation animation = clockKey(raw, moving) == null ? a : a.with(clocks.get(clockKey(raw, moving)));
            (right ? raw.rightAnimations : raw.animations.computeIfAbsent(part, p -> new ArrayList<>())).add(animation);
            raw.animated.add(animation.describe(moving.link, moving.link == null || raw.leaders.get(moving.link) == moving ? moving.speed : null) + " on " + moving.on);
        });
    }

    /** null: it runs on the real time. */
    private static String clockKey(Raw raw, Moving moving) {
        return moving.value != null || moving.link == null && moving.speed == null ? null : raw.id + (moving.link != null ? " link " + moving.link : " animation " + moving.number);
    }

    private static ThemeAnimation.Speed speedOf(Raw raw, Moving moving) {
        Moving leader = moving.link != null ? raw.leaders.get(moving.link) : moving;
        return leader != null && leader.speed != null ? leader.speed : ThemeAnimation.Speed.STEADY;
    }

    /**
     * Reads and checks the picture of one entry of {@code "animations"}. It has to come from the same resource pack as the picture it lies on,
     * like an overlay; else it is missing, quietly. What it reaches beyond the place counts over all its pictures, so the things above the orbs
     * and the belt stand still.
     */
    private static void readAnimation(ResourceManager manager, Raw raw, Moving moving) {
        boolean right = !ThemePart.ORB_FRAME.file().equals(moving.on) && moving.on.equals(raw.right);
        ThemePart part = right ? ThemePart.ORB_FRAME : ThemePart.byFile(moving.on);
        Graphic canvas = right ? raw.rightFrame : raw.own.get(part);
        if (canvas == null) {
            if (!right) { // a right frame that is missing or failed has its own warning
                warn(raw.id, "theme.json: " + moving.where + " lies on " + moving.on + ", but the theme has no picture of its own for it; left out");
            }
            return;
        }
        ResourceLocation location = raw.location(moving.file);
        if (manager.getResource(location).isEmpty()) {
            warn(raw.id, "theme.json: " + moving.where + ": the theme has no " + moving.file + ".png; left out");
            return;
        }
        Resource resource = companion(manager, location, canvas);
        if (resource == null) {
            return;
        }
        try {
            String[] problem = new String[1];
            String pack = resource.sourcePackId();
            Pixels strip = raw.strips.get(moving.file + "|" + pack);
            if (strip == null) {
                strip = pixels(resource, scaleOf(raw, resource, moving.file, problem, null));
                if (problem[0] == null) {
                    raw.strips.put(moving.file + "|" + pack, strip);
                }
            }
            int scale = strip.scale;
            int pw = strip.w;
            int ph = strip.h / moving.frames;
            if (problem[0] == null && strip.h % moving.frames != 0) {
                problem[0] = "is " + strip.h + " pixels high, which cannot be divided into " + moving.frames + " frames of the same height";
            }
            if (problem[0] == null && (pw % scale != 0 || ph % scale != 0)) {
                problem[0] = (moving.frames > 1 ? "has frames of " : "is ") + pw + " x " + ph + ", which is no whole multiple of its scale " + scale;
            }
            if (problem[0] != null) {
                warn(raw.id, moving.where + ": " + moving.file + ".png " + problem[0] + "; left out");
                return;
            }
            int w = pw / scale;
            int h = ph / scale;
            boolean own = scale > 1 || !manager.getResource(location).get().sourcePackId().equals(pack);
            Cells cells = new Cells(moving.x, moving.y, w, h, new BitSet());
            Graphic.Edges edges = Graphic.Edges.NONE;
            String covers = null;
            List<Graphic> pictures = new ArrayList<>();
            for (int i = 0; i < moving.frames; i++) {
                int[] pixels = new int[pw * ph];
                for (int py = 0; py < ph; py++) {
                    for (int px = 0; px < pw; px++) {
                        pixels[py * pw + (moving.mirror ? pw - 1 - px : px)] = strip.argb[(i * ph + py) * pw + px];
                    }
                }
                edges = edges.max(edges(pixels, pw, ph, scale, moving.x, moving.y, part));
                cells.addVisible(pixels, pw, ph, scale);
                if (covers == null && part == ThemePart.ORB_FRAME) {
                    clearOver(raw.framePixels[right ? 1 : 0], pixels, pw, ph, scale, moving.x, moving.y);
                    covers = liquidCovered(pixels, pw, ph, scale, moving.x, moving.y, right, raw.grooveFrom, raw.grooveTo, raw.grooveCovered.get(right ? 1 : 0));
                }
                Graphic.Slice slice = moving.frames > 1 ? new Graphic.Slice(i, moving.frames) : null;
                ResourceLocation texture = slice != null ? ScaledTexture.location(location, slice) : own ? ScaledTexture.location(location) : location;
                pictures.add(new Graphic(texture, w, h, moving.x, moving.y, part.width(), part.height(), raw.id, Graphic.Edges.NONE, null, location, scale, pack, 0,
                        null, slice));
            }
            if (covers != null) {
                warn(raw.id, moving.where + ": " + moving.file + ".png " + covers + "; used anyway");
            }
            raw.read.put(moving, new ThemeAnimation(moving.file, pictures, moving.pulse, moving.from, moving.to, moving.time, moving.start, moving.mirror, moving.reverse,
                    null, moving.value, cells));
            // the edges of the left frame count for both orbs
            Graphic left = raw.own.get(part);
            raw.own.put(part, left.reaching(right ? edges.mirrored() : edges));
            Scaled scaled = new Scaled(moving.file + ".png", scale, pack.equals(raw.pack) ? "" : pack, false);
            if (scale > 1 && !raw.scaled.contains(scaled)) {
                raw.scaled.add(scaled);
            }
        } catch (Exception e) {
            warn(raw.id, moving.where + ": " + moving.file + ".png cannot be read (" + e + "); left out");
        }
    }

    private static Pixels pixels(Resource resource, int scale) throws IOException {
        try (InputStream in = resource.open(); NativeImage image = NativeImage.read(in)) {
            int w = image.getWidth();
            int h = image.getHeight();
            int[] pixels = new int[w * h];
            for (int py = 0; py < h; py++) {
                for (int px = 0; px < w; px++) {
                    // only the alpha is looked at
                    pixels[py * w + px] = image.getPixelRGBA(px, py);
                }
            }
            return new Pixels(pixels, w, h, scale, 0, 0);
        }
    }

    /** An animation covers nothing where the frame below it is opaque anyway (a gear over its own disc, over the groove). */
    private static void clearOver(Pixels frame, int[] pixels, int w, int h, int scale, int x, int y) {
        for (int py = 0; frame != null && py < h; py++) {
            for (int px = 0; px < w; px++) {
                if (frame.opaqueAt(x + (px + 0.5) / scale, y + (py + 0.5) / scale)) {
                    pixels[py * w + px] = 0;
                }
            }
        }
    }

    /**
     * The file that belongs to a canvas: from the same resource pack as its picture (a pack that replaces only the canvas of a theme: what the
     * theme has for it does not fit), else null. The canvas may come from a lower pack (a graphic of "Forge" above it failed): then the file of
     * that pack belongs to it.
     */
    private static Resource companion(ResourceManager manager, ResourceLocation location, Graphic canvas) {
        Optional<Resource> top = manager.getResource(location);
        Optional<Resource> canvasTop = manager.getResource(canvas.source());
        if (top.isEmpty() || canvasTop.isEmpty() || top.get().sourcePackId().equals(canvas.pack())) {
            return canvasTop.isEmpty() ? null : top.orElse(null);
        }
        return canvasTop.get().sourcePackId().equals(canvas.pack()) ? null
                : manager.getResourceStack(location).stream().filter(r -> r.sourcePackId().equals(canvas.pack())).findFirst().orElse(null);
    }

    /**
     * The sprite of the {@code theme.json} as both graphics of the armor shield. A picture goes first, so a resource pack can replace the
     * sprite of a theme with pictures like any other graphic.
     */
    private static void shieldSprite(ResourceManager manager, Raw raw) {
        ShieldSprite s = raw.shieldSprite;
        ThemePart shield = ThemePart.ARMOR_SHIELD;
        for (ThemePart part : new ThemePart[] {shield, ThemePart.ARMOR_SHIELD_TOUGH}) {
            Optional<Resource> picture = manager.getResource(raw.location(part.file()));
            if (picture.isPresent()) {
                if (picture.get().sourcePackId().equals(raw.pack)) {
                    warn(raw.id, "theme.json: \"sprites\" has \"" + shield.file() + "\", but the theme also has " + part.file() + ".png; the sprite is not used");
                }
                return;
            }
        }
        ResourceLocation file = s.sprite.withPath(path -> "textures/gui/sprites/" + path + ".png");
        Optional<Resource> resource = manager.getResource(file);
        if (resource.isEmpty()) {
            warn(raw.id, shield.file() + ": the sprite " + s.sprite + " is missing (no " + file + "); using the shield of " + fallbackOf(raw));
            return;
        }
        try (InputStream in = resource.get().open(); NativeImage image = NativeImage.read(in)) {
            // only whether it can be read: the sprite itself is drawn from the GUI atlas
        } catch (Exception e) {
            warn(raw.id, shield.file() + ": the sprite " + s.sprite + " cannot be read (" + e + "); using the shield of " + fallbackOf(raw));
            return;
        }
        int x = s.offset != null ? s.offset[0] : middle(s.width, shield.width());
        int y = s.offset != null ? s.offset[1] : middle(s.height, shield.height());
        String pack = resource.get().sourcePackId();
        raw.own.put(shield, Graphic.ofSprite(s.sprite, 0xFFFFFF, s.width, s.height, x, y, shield, raw.id, pack));
        raw.own.put(ThemePart.ARMOR_SHIELD_TOUGH, Graphic.ofSprite(s.sprite, s.toughTint, s.width, s.height, x, y, ThemePart.ARMOR_SHIELD_TOUGH, raw.id, pack));
        raw.sprites.add(shield.file() + " = " + s.sprite + ", " + s.width + " x " + s.height + " (" + pack + ")");
    }

    /**
     * null: missing (quietly) or failed a check (warning). A graphic of "Forge" that fails is replaced by the one of the next resource pack
     * below that passes, since there is no theme behind "Forge" to take it from.
     */
    private static Graphic graphic(ResourceManager manager, Raw raw, ThemePart part, String file, boolean right) {
        ResourceLocation location = raw.location(file);
        Optional<Resource> resource = manager.getResource(location);
        if (resource.isEmpty()) {
            if (right) {
                warn(raw.id, file + ".png (orbFrame.right) is missing, using the mirror image");
            }
            return null;
        }
        if (right || !raw.id.equals(FORGE)) {
            return graphic(raw, part, file, right, location, resource.get(), false, fallbackOf(raw));
        }
        List<Resource> stack = manager.getResourceStack(location); // the lowest pack first
        Resource top = resource.get();
        for (int below = stack.size() - 2; ; below--) {
            boolean lower = top != resource.get();
            Graphic g = graphic(raw, part, file, false, location, top, lower, below >= 0 ? "the next resource pack below (" + stack.get(below).sourcePackId() + ")"
                    : fallbackOf(raw));
            if (g != null || below < 0) {
                return g;
            }
            top = stack.get(below);
        }
    }

    /**
     * Reads and checks one picture.
     *
     * @param lower   it is not the one of the highest pack (see {@link ScaledTexture#location})
     * @param instead where the graphic comes from if this one fails, for the warning
     */
    private static Graphic graphic(Raw raw, ThemePart part, String file, boolean right, ResourceLocation location, Resource resource, boolean lower,
            String instead) {
        try (InputStream in = resource.open(); NativeImage image = NativeImage.read(in)) {
            String[] problem = new String[1];
            List<float[]> covered = part == ThemePart.ORB_FRAME ? new ArrayList<>() : null;
            int scale = scaleOf(raw, resource, file, problem, covered);
            int pw = image.getWidth();
            int ph = image.getHeight();
            if (problem[0] == null && (pw % scale != 0 || ph % scale != 0)) {
                problem[0] = "is " + pw + " x " + ph + ", which is no whole multiple of its scale " + scale + " (one GUI pixel is " + scale + " x " + scale
                        + " pixels of the picture)";
            }
            if (problem[0] == null && scale > 1 && (part == ThemePart.LEVEL_MEDALLION_RING || part == ThemePart.LEVEL_MEDALLION_FILL
                    || part == ThemePart.LEVEL_MEDALLION_FILL_TOP)) {
                problem[0] = "has scale " + scale + ", but the code draws it pixel by pixel; it must have scale 1";
            }
            if (problem[0] != null) {
                warn(raw.id, file + ".png " + problem[0] + "; using the one of " + instead);
                return null;
            }
            // from here on in GUI pixels
            int w = pw / scale;
            int h = ph / scale;
            int[] given = raw.offset(part);
            // without an offset the box is in the middle of the picture
            int[] offset = given != null ? given : new int[] {-((w - part.width()) / 2), -((h - part.height()) / 2)};
            // a right frame of its own sits where the mirror image of the left canvas would be
            int x = right ? part.width() - offset[0] - w : offset[0];
            int y = offset[1];
            String size = size(pw, ph, scale);
            String check = null;
            if (x > 0 || y > 0 || x + w < part.width() || y + h < part.height()) {
                check = w < part.width() || h < part.height()
                        ? "is " + size + ", smaller than its place of " + part.width() + " x " + part.height()
                        : "is " + size + " with its place at " + -x + "," + -y + (given != null ? " (offset " + x + "," + y + " in the theme.json)"
                                : " (in the middle, no offset in the theme.json)") + "; the whole place of " + part.width() + " x " + part.height()
                                + " must be inside the picture";
            }
            int[] pixels = new int[pw * ph];
            for (int py = 0; py < ph; py++) {
                for (int px = 0; px < pw; px++) {
                    int abgr = image.getPixelRGBA(px, py);
                    pixels[py * pw + px] = abgr & 0xFF00FF00 | (abgr & 0xFF) << 16 | abgr >> 16 & 0xFF;
                }
            }
            int soft = 0;
            if (check == null && part == ThemePart.ORB_FRAME) {
                check = liquidCovered(pixels, pw, ph, scale, x, y, right, raw.grooveFrom, raw.grooveTo, covered);
                if (check == null) {
                    raw.grooveCovered.set(right ? 1 : 0, covered);
                    soft = soft(pixels, pw, ph, scale, x, y, right, raw.grooveFrom, raw.grooveTo);
                    if (scale > 1) {
                        // /hudscope themes: whether the frame cuts glass and groove at its own resolution (only frames of a higher resolution)
                        String pack = resource.sourcePackId();
                        raw.edges.add(file + ".png" + (pack.equals(raw.pack) ? "" : " (" + pack + ")") + ": " + lastSoft);
                    }
                }
            }
            if (check != null) {
                warn(raw.id, file + ".png " + check + "; using the one of " + instead);
                return null;
            }
            String covers = covers(pixels, pw, ph, scale, x, y, part);
            if (covers != null) {
                warn(raw.id, file + ".png " + covers + "; used anyway");
            }
            if (part == ThemePart.ORB_FRAME) {
                raw.framePixels[right ? 1 : 0] = new Pixels(pixels, pw, ph, scale, x, y);
                raw.frameCells[right ? 1 : 0] = Cells.opaque(pixels, pw, ph, scale, x, y);
            }
            if (!right && (part == ThemePart.BELT || part == ThemePart.BELT_FLAT || ON_BELT.containsValue(part))) {
                raw.masks.put(part, Mask.of(pixels, pw, scale, w, h, x, y));
            }
            boolean keep = part == ThemePart.LEVEL_MEDALLION_RING || part == ThemePart.LEVEL_MEDALLION_FILL || part == ThemePart.LEVEL_MEDALLION_FILL_TOP;
            String pack = resource.sourcePackId();
            if (scale > 1) {
                raw.scaled.add(new Scaled(file + ".png", scale, pack.equals(raw.pack) ? "" : pack, part.kind() == ThemePart.Kind.OVERLAY));
            }
            return new Graphic(scale > 1 || lower ? ScaledTexture.location(location) : location, w, h, x, y, part.width(), part.height(), raw.id,
                    edges(pixels, pw, ph, scale, x, y, part), keep ? pixels : null, location, scale, pack, soft, null, null);
        } catch (Exception e) {
            warn(raw.id, file + ".png cannot be read (" + e + "); using the one of " + instead);
            return null;
        }
    }

    /** "369 x 72", or for a higher scale "369 x 72 GUI pixels (1476 x 288 at scale 4)". */
    private static String size(int pw, int ph, int scale) {
        return scale == 1 ? pw + " x " + ph : pw / scale + " x " + ph / scale + " GUI pixels (" + pw + " x " + ph + " at scale " + scale + ")";
    }

    /**
     * The scale of a picture: from its {@code .png.mcmeta} (section {@code "hudscope"}, key {@code "scale"}), else the one of the
     * {@code theme.json} if the picture is from the same pack, else 1. A broken {@code .mcmeta} or scale puts the reason into
     * {@code problem[0]} (the picture then comes from the fallback theme); unknown keys only give a warning.
     * <p>
     * An orb frame ({@code covered} not null) may also say where its ornaments lie in front of the groove on purpose:
     * {@code "grooveCovered": [[60, 100], ...]}, ranges in degrees like {@code groove}; the groove runs on under them, and the check leaves
     * them out. A broken entry gives a warning and is left out.
     */
    private static int scaleOf(Raw raw, Resource resource, String file, String[] problem, List<float[]> covered) {
        int scale = resource.sourcePackId().equals(raw.pack) ? raw.scale : 1;
        Optional<JsonObject> section;
        try {
            section = resource.metadata().getSection(SECTION);
        } catch (Exception e) {
            problem[0] = "has a " + file + ".png.mcmeta that cannot be read (" + e.getMessage() + ")";
            return 1;
        }
        if (section.isEmpty()) {
            return scale;
        }
        List<String> problems = new ArrayList<>();
        unknownKeys(file + ".png.mcmeta, section " + Constants.MOD_ID, section.get(), covered != null ? List.of("scale", "grooveCovered") : List.of("scale"),
                problems);
        if (covered != null && section.get().has("grooveCovered")) {
            JsonElement list = section.get().get("grooveCovered");
            if (!list.isJsonArray()) {
                problems.add(file + ".png.mcmeta: \"grooveCovered\": " + list + " needs a list of [from, to] in degrees; ignored");
            } else {
                for (JsonElement range : list.getAsJsonArray()) {
                    Double from = range.isJsonArray() && range.getAsJsonArray().size() == 2 ? number(range.getAsJsonArray().get(0)) : null;
                    Double to = range.isJsonArray() && range.getAsJsonArray().size() == 2 ? number(range.getAsJsonArray().get(1)) : null;
                    if (from == null || to == null || from < 0 || to > 180 || from >= to) {
                        problems.add(file + ".png.mcmeta: \"grooveCovered\" has " + range + ", which is no [from, to] with 0 <= from < to <= 180; ignored");
                    } else {
                        covered.add(new float[] {from.floatValue(), to.floatValue()});
                    }
                }
            }
        }
        problems.forEach(p -> warn(raw.id, p));
        if (section.get().has("scale")) {
            Integer own = integer(section.get().get("scale"));
            if (own == null || own < 1 || own > MAX_SCALE) {
                problem[0] = "has \"scale\": " + section.get().get("scale") + " in its .png.mcmeta, which must be a whole number from 1 to " + MAX_SCALE;
                return 1;
            }
            scale = own;
        }
        return scale;
    }

    /**
     * An overlay of a canvas; null if it is missing or comes from another resource pack than the canvas picture (a pack that replaces
     * only the canvas of a theme: the overlays of the theme do not fit it), both quietly, or if it is broken (warning). It may have a
     * scale of its own; it must be as large as its canvas in GUI pixels (as wide, {@link ThemePart#stages} times as high).
     */
    private static Graphic overlay(ResourceManager manager, Raw raw, ThemePart part, String file, Graphic canvas) {
        ResourceLocation location = raw.location(file);
        Resource resource = companion(manager, location, canvas);
        if (resource == null) {
            return null;
        }
        boolean lower = !manager.getResource(location).get().sourcePackId().equals(resource.sourcePackId());
        try (InputStream in = resource.open(); NativeImage image = NativeImage.read(in)) {
            String[] problem = new String[1];
            int scale = scaleOf(raw, resource, file, problem, null);
            int pw = image.getWidth();
            int ph = image.getHeight();
            int wanted = canvas.height() * part.stages();
            if (problem[0] == null && (pw % scale != 0 || ph % scale != 0 || pw / scale != canvas.width() || ph / scale != wanted)) {
                problem[0] = "is " + size(pw, ph, scale) + ", must be " + canvas.width() + " x " + wanted + (scale > 1 || canvas.scale() > 1 ? " GUI pixels" : "")
                        + " (as wide as its graphic, " + part.stages() + " times as high)";
            }
            if (problem[0] != null) {
                warn(raw.id, file + ".png " + problem[0] + "; no " + part.name().toLowerCase(Locale.ROOT) + " effect");
                return null;
            }
            String pack = resource.sourcePackId();
            if (scale > 1) {
                raw.scaled.add(new Scaled(file + ".png", scale, pack.equals(raw.pack) ? "" : pack, part.kind() == ThemePart.Kind.OVERLAY));
            }
            return new Graphic(scale > 1 || lower ? ScaledTexture.location(location) : location, canvas.width(), wanted, canvas.x(), canvas.y(), canvas.boxWidth(),
                    canvas.boxHeight(), raw.id, Graphic.Edges.NONE, null, location, scale, pack, 0, null, null);
        } catch (Exception e) {
            warn(raw.id, file + ".png cannot be read (" + e + "); no " + part.name().toLowerCase(Locale.ROOT) + " effect");
            return null;
        }
    }

    private static String fallbackOf(Raw raw) {
        return raw.id.equals(FORGE) ? "nothing (Forge has no fallback)" : String.valueOf(raw.fallback != null ? raw.fallback : FORGE);
    }

    /**
     * {@link #glass}; a picture in a higher resolution may cut glass and groove at its own resolution: only their cores must be free
     * ({@link #glassFine}). null: fine.
     */
    private static String liquidCovered(int[] pixels, int w, int h, int scale, int x, int y, boolean right, float from, float to, List<float[]> covered) {
        String check = glass(pixels, w, h, scale, x, y, right, from, to, covered);
        return check == null || scale == 1 ? check : glassFine(pixels, w, h, scale, x, y, right, from, to, covered);
    }

    /**
     * The glass and the groove of an orb frame must be free: no pixel with any alpha in the glass (GUI pixels whose middle is at r < 27.5
     * from the middle of pixel 40,40 of the box) above the claw zone, and none in the groove (r 31.5 to 35.5) between {@code from} and
     * {@code to} degrees on the outer side. These are the GUI pixels the liquid shader fills; a picture of scale s is checked by the GUI
     * pixel each of its pixels lies in, so its cut-out is a stair of whole GUI pixels like the liquid (no gap between them). Ranges in
     * {@code covered} (ornaments in front of the groove on purpose, from the {@code .png.mcmeta}) are left out. null: fine.
     *
     * @param w     size of the picture in its own pixels
     * @param x     where it starts in the box, in GUI pixels
     * @param right the frame of the right orb: its outer side is the right one
     */
    static String glass(int[] pixels, int w, int h, int scale, int x, int y, boolean right, float from, float to, List<float[]> covered) {
        int glass = 0;
        int groove = 0;
        String firstGlass = null;
        String firstGroove = null;
        for (int py = 0; py < h; py++) {
            int dy = y + Math.floorDiv(py, scale) - 40;
            for (int px = 0; px < w; px++) {
                if (pixels[py * w + px] >>> 24 == 0) {
                    continue;
                }
                int dx = x + Math.floorDiv(px, scale) - 40;
                float d2 = dx * dx + dy * dy;
                if (d2 < 756.25f && dy < CLAW_ROWS) {
                    glass++;
                    if (firstGlass == null) {
                        firstGlass = (dx + 40) + "," + (dy + 40);
                    }
                } else if (d2 > 992.25f && d2 < 1260.25f) {
                    float angle = (float) Math.toDegrees(Math.atan2(right ? dx : -dx, dy));
                    if (angle >= from && angle <= to && !inside(angle, covered)) {
                        groove++;
                        if (firstGroove == null) {
                            firstGroove = (dx + 40) + "," + (dy + 40);
                        }
                    }
                }
            }
        }
        if (glass == 0 && groove == 0) {
            return null;
        }
        List<String> parts = new ArrayList<>();
        if (glass > 0) {
            parts.add(glass + " pixel(s) in the glass above the claws (r < 27.5 around 40,40 of the box, from " + CLAW_ROWS + " rows below the middle on "
                    + "the claws may reach in), first at " + firstGlass);
        }
        if (groove > 0) {
            parts.add(groove + " pixel(s) in the groove (r 31.5 to 35.5, " + from + " to " + to + " degrees" + (covered != null && !covered.isEmpty()
                    ? ", outside its grooveCovered" : "") + "), first at " + firstGroove);
        }
        return "covers the liquid: " + String.join("; ", parts) + " (box coordinates" + (scale > 1 ? " in GUI pixels; pixels of the picture at scale "
                + scale : "") + "); they must be fully transparent";
    }

    /**
     * In a picture of a higher resolution only the cores of glass and groove must be free, by the middle of each pixel of the picture: the
     * glass up to r 27 (above the claw zone), the groove from r 32 to 35 between {@code from} and {@code to} degrees outside {@code covered}.
     * Its pixels may reach into the outermost half GUI pixel of the liquid and of the groove, so the picture can cut both at its own
     * resolution; what the liquid would leave free there it hides by {@link #soft}. null: fine.
     */
    static String glassFine(int[] pixels, int w, int h, int scale, int x, int y, boolean right, float from, float to, List<float[]> covered) {
        int glass = 0;
        int groove = 0;
        String firstGlass = null;
        String firstGroove = null;
        for (int py = 0; py < h; py++) {
            int row = y + Math.floorDiv(py, scale) - 40;
            float fy = y + (py + 0.5f) / scale - 40.5f;
            for (int px = 0; px < w; px++) {
                if (pixels[py * w + px] >>> 24 == 0) {
                    continue;
                }
                float fx = x + (px + 0.5f) / scale - 40.5f;
                float r2 = fx * fx + fy * fy;
                if (r2 < GLASS_CORE * GLASS_CORE && row < CLAW_ROWS) {
                    glass++;
                    if (firstGlass == null) {
                        firstGlass = px + "," + py;
                    }
                } else if (r2 > GROOVE_CORE_IN * GROOVE_CORE_IN && r2 < GROOVE_CORE_OUT * GROOVE_CORE_OUT) {
                    float angle = (float) Math.toDegrees(Math.atan2(right ? fx : -fx, fy));
                    // the soft edges of the end caps may reach a little into both ends
                    if (angle >= from + END_SOFT && angle <= to - END_SOFT && !inside(angle, covered)) {
                        groove++;
                        if (firstGroove == null) {
                            firstGroove = px + "," + py;
                        }
                    }
                }
            }
        }
        if (glass == 0 && groove == 0) {
            return null;
        }
        List<String> parts = new ArrayList<>();
        if (glass > 0) {
            parts.add(glass + " pixel(s) in the glass above the claws (r < " + GLASS_CORE + " around the middle of 40,40 of the box), first at " + firstGlass);
        }
        if (groove > 0) {
            parts.add(groove + " pixel(s) in the groove (r " + GROOVE_CORE_IN + " to " + GROOVE_CORE_OUT + ", " + (from + END_SOFT) + " to " + (to - END_SOFT) + " degrees"
                    + (covered != null && !covered.isEmpty() ? ", outside its grooveCovered" : "") + "), first at " + firstGroove);
        }
        return "covers the liquid: " + String.join("; ", parts) + " (pixels of the picture at scale " + scale + "); they must be fully transparent";
    }

    /** A higher resolution: the glass must be free up to this radius (GUI px, middle of each pixel of the picture), the groove between these. */
    static final float GLASS_CORE = 27f;
    static final float GROOVE_CORE_IN = 32f;
    static final float GROOVE_CORE_OUT = 35f;
    /** Degrees at both ends of the groove where the soft edge of an end cap may lie (the fill runs on under the cap). */
    static final float END_SOFT = 0.5f;
    /** A pixel of a frame with less alpha than this lets the fill below show through. */
    static final int SEE_THROUGH = 250;
    /**
     * A soft frame: the liquid fills the GUI pixels whose middle is closer than {@link #GLASS_UNDER}, the groove those from
     * {@link #GROOVE_UNDER_IN} to {@link #GROOVE_UNDER_OUT} (in the angles of the groove, one degree more at both ends), and the fine bar may
     * reach {@link #SOFT_ANGLE} degrees beyond the groove. A picture of a higher resolution may leave a round hole a bit larger than the
     * GUI pixels of the liquid ({@link #GLASS_HOLE}, the groove {@link #GROOVE_HOLE_IN} to {@link #GROOVE_HOLE_OUT}).
     */
    public static final float GLASS_UNDER = 29f;
    public static final float GROOVE_UNDER_IN = 30.5f;
    public static final float GROOVE_UNDER_OUT = 36.5f;
    public static final float SOFT_ANGLE = 2.5f;
    static final float GLASS_HOLE = 27.75f;
    static final float GROOVE_HOLE_IN = 31.25f;
    static final float GROOVE_HOLE_OUT = 35.75f;

    /**
     * Whether the frame hides a liquid and a groove that reach a little under it ({@link Graphic#SOFT_GLASS}, {@link Graphic#SOFT_GROOVE}):
     * every pixel of the frame in the GUI pixels the fill gets in addition must be opaque, except the round hole a picture of a higher
     * resolution may cut there. A frame that does not hide it keeps the fill in the GUI pixels of 0.4.0 (as before, nothing shows beside
     * the hole). The first pixel that lets the fill show goes to the log.
     */
    static int soft(int[] pixels, int w, int h, int scale, int x, int y, boolean right, float from, float to) {
        String glass = null;
        String groove = null;
        float under2 = GLASS_UNDER * GLASS_UNDER;
        float in2 = GROOVE_UNDER_IN * GROOVE_UNDER_IN;
        float out2 = GROOVE_UNDER_OUT * GROOVE_UNDER_OUT;
        for (int py = 0; py < h && (glass == null || groove == null); py++) {
            int dy = y + Math.floorDiv(py, scale) - 40;
            float fy = y + (py + 0.5f) / scale - 40.5f;
            for (int px = 0; px < w; px++) {
                if (pixels[py * w + px] >>> 24 >= SEE_THROUGH) {
                    continue;
                }
                int dx = x + Math.floorDiv(px, scale) - 40;
                float d2 = dx * dx + dy * dy;
                float fx = x + (px + 0.5f) / scale - 40.5f;
                float r2 = fx * fx + fy * fy;
                if (glass == null && d2 >= 756.25f && d2 < under2 && (scale == 1 || r2 >= GLASS_HOLE * GLASS_HOLE)) {
                    glass = px + "," + py;
                }
                if (groove == null && d2 > in2 && d2 < out2) {
                    float angle = (float) Math.toDegrees(Math.atan2(right ? dx : -dx, dy));
                    boolean before = d2 > 992.25f && d2 < 1260.25f && angle >= from - 1f && angle <= to + 1f;
                    if (!before && angle >= from - SOFT_ANGLE && angle <= to + SOFT_ANGLE) {
                        float fine = (float) Math.toDegrees(Math.atan2(right ? fx : -fx, fy));
                        boolean hole = scale > 1 && r2 > GROOVE_HOLE_IN * GROOVE_HOLE_IN && r2 < GROOVE_HOLE_OUT * GROOVE_HOLE_OUT && fine >= from - 1.5f
                                && fine <= to + 1.5f;
                        if (!hole) {
                            groove = px + "," + py;
                        }
                    }
                }
            }
        }
        lastSoft = glass == null && groove == null ? "glass and groove at the resolution of the picture"
                : (glass == null ? "glass at the resolution of the picture" : "glass in whole GUI pixels (see-through at " + glass + " of the picture"
                        + ")") + ", " + (groove == null ? "groove at the resolution of the picture" : "groove in whole GUI pixels (see-through at "
                        + groove + " of the picture)");
        return (glass == null ? Graphic.SOFT_GLASS : 0) | (groove == null ? Graphic.SOFT_GROOVE : 0);
    }

    /** What {@link #soft} found last, for the log. */
    static String lastSoft = "";

    /** The angle lies in one of the ranges (null or empty: none). */
    private static boolean inside(float angle, List<float[]> ranges) {
        if (ranges != null) {
            for (float[] r : ranges) {
                if (angle >= r[0] && angle <= r[1]) {
                    return true;
                }
            }
        }
        return false;
    }

    /**
     * Pixels with any alpha in the area the code draws on under or in this graphic ({@link ThemePart#contentArea}), apart from
     * {@link #CONTENT_CORNER} GUI pixels in each corner; each pixel of the picture counts by its middle. null: none.
     */
    static String covers(int[] pixels, int w, int h, int scale, int x, int y, ThemePart part) {
        int[] area = part.contentArea();
        if (area == null) {
            return null;
        }
        int count = 0;
        String first = null;
        for (int py = 0; py < h; py++) {
            int by = (int) Math.floor(y + (py + 0.5) / scale);
            if (by < area[1] || by >= area[1] + area[3]) {
                continue;
            }
            boolean cornerY = by < area[1] + CONTENT_CORNER || by >= area[1] + area[3] - CONTENT_CORNER;
            for (int px = 0; px < w; px++) {
                int bx = (int) Math.floor(x + (px + 0.5) / scale);
                if (bx < area[0] || bx >= area[0] + area[2] || pixels[py * w + px] >>> 24 == 0) {
                    continue;
                }
                boolean cornerX = bx < area[0] + CONTENT_CORNER || bx >= area[0] + area[2] - CONTENT_CORNER;
                if (cornerX && cornerY) {
                    continue;
                }
                count++;
                if (first == null) {
                    first = bx + "," + by;
                }
            }
        }
        return count == 0 ? null : "covers " + part.contentName() + ": " + count + " pixel(s) in the " + area[2] + " x " + area[3] + " at " + area[0] + ","
                + area[1] + " of its place (only " + CONTENT_CORNER + " x " + CONTENT_CORNER + " in each corner may be covered), first at " + first;
    }

    /** Bounding box of the pixels with any alpha, beyond the box, in whole GUI pixels. */
    private static Graphic.Edges edges(int[] pixels, int w, int h, int scale, int x, int y, ThemePart part) {
        int minX = Integer.MAX_VALUE;
        int minY = Integer.MAX_VALUE;
        int maxX = Integer.MIN_VALUE;
        int maxY = Integer.MIN_VALUE;
        for (int py = 0; py < h; py++) {
            for (int px = 0; px < w; px++) {
                if (pixels[py * w + px] >>> 24 != 0) {
                    minX = Math.min(minX, px);
                    maxX = Math.max(maxX, px);
                    minY = Math.min(minY, py);
                    maxY = Math.max(maxY, py);
                }
            }
        }
        if (maxX < 0) {
            return Graphic.Edges.NONE;
        }
        int left = Math.floorDiv(minX, scale) + x;
        int top = Math.floorDiv(minY, scale) + y;
        int right = Math.floorDiv(maxX, scale) + 1 + x;
        int bottom = Math.floorDiv(maxY, scale) + 1 + y;
        return new Graphic.Edges(Math.max(0, -top), Math.max(0, bottom - part.height()), Math.max(0, -left), Math.max(0, right - part.width()));
    }

    // ------------------------------------------------------------------------------------------------ parts behind the belt

    /** The parts with a picture of the theme that sit on or at the belt, for {@link #behindBelt}. */
    private static final Map<HudPart, ThemePart> ON_BELT = new EnumMap<>(Map.of(HudPart.SHIELD, ThemePart.ARMOR_SHIELD, HudPart.MEDALLION,
            ThemePart.LEVEL_MEDALLION, HudPart.CAST_BAR, ThemePart.CASTBAR));
    /** From this share on a part counts as hidden by the belt. */
    private static final float BEHIND = 0.9f;

    /**
     * The GUI pixels of a picture that are covered (at least half opaque on average).
     *
     * @param x where the picture starts in its place
     */
    private record Mask(int x, int y, int w, int h, boolean[] solid) {
        static Mask of(int[] pixels, int pw, int scale, int w, int h, int x, int y) {
            boolean[] solid = new boolean[w * h];
            for (int py = 0; py < h; py++) {
                for (int px = 0; px < w; px++) {
                    int alpha = 0;
                    for (int i = 0; i < scale * scale; i++) {
                        alpha += pixels[(py * scale + i / scale) * pw + px * scale + i % scale] >>> 24;
                    }
                    solid[py * w + px] = alpha * 2 >= 255 * scale * scale;
                }
            }
            return new Mask(x, y, w, h, solid);
        }

        /** By coordinates of the place. */
        boolean at(int px, int py) {
            int cx = px - x;
            int cy = py - y;
            return cx >= 0 && cy >= 0 && cx < w && cy < h && solid[cy * w + cx];
        }

        /** The share of this picture that another one covers, whose place starts {@code dx, dy} from the place of this one. */
        float coveredBy(Mask other, int dx, int dy) {
            int all = 0;
            int covered = 0;
            for (int py = y; py < y + h; py++) {
                for (int px = x; px < x + w; px++) {
                    if (at(px, py)) {
                        all++;
                        covered += other.at(px - dx, py - dy) ? 1 : 0;
                    }
                }
            }
            return all == 0 ? 0f : (float) covered / all;
        }
    }

    /**
     * A warning if the {@code "layers"} of the theme put a part behind the belt that the belt hides nearly whole at its default place. (That is
     * fine for a player who moves the part, not for a theme.)
     */
    private static void behindBelt(Raw raw, Map<ThemePart, Graphic> parts, Map<ResourceLocation, Raw> raws) {
        if (raw.layers.isEmpty()) {
            return;
        }
        int beltLayer = raw.layers.getOrDefault(HudPart.BELT, HudPart.BELT.defaultLayer());
        ON_BELT.forEach((part, file) -> {
            int layer = raw.layers.getOrDefault(part, part.defaultLayer());
            Mask mask = mask(file, parts, raws);
            if (mask == null || HudLayers.inFront(part, layer, HudPart.BELT, beltLayer)) {
                return;
            }
            for (ThemePart belt : new ThemePart[] {ThemePart.BELT, ThemePart.BELT_FLAT}) {
                Mask cover = mask(belt, parts, raws);
                if (cover == null) {
                    continue;
                }
                int left = part.dock().resolveX(belt.width(), 0, 0) + part.baseX();
                int top = part.dock().resolveY(belt.height(), 0, 0) + part.baseY();
                float share = mask.coveredBy(cover, -left, -top);
                if (share >= BEHIND) {
                    warn(raw.id, file.file() + ".png: " + Math.round(share * 100f) + " % of it are behind " + belt.file() + ".png (layers: " + part.key() + " "
                            + HudLayers.show(layer) + ", belt " + HudLayers.show(beltLayer) + ")");
                }
            }
        });
    }

    /** The mask of the picture the theme draws for this part; null: none (missing, or a sprite of the game). */
    private static Mask mask(ThemePart part, Map<ThemePart, Graphic> parts, Map<ResourceLocation, Raw> raws) {
        Graphic g = parts.get(part);
        Raw owner = g != null && g.sprite() == null ? raws.get(g.theme()) : null;
        return owner != null ? owner.masks.get(part) : null;
    }

    // ------------------------------------------------------------------------------------------------ putting a theme together

    private static Theme resolve(Raw raw, Map<ResourceLocation, Raw> raws) {
        Map<ThemePart, Graphic> parts = new EnumMap<>(ThemePart.class);
        Map<ThemePart, Graphic> overlays = new EnumMap<>(ThemePart.class);
        for (ThemePart part : ThemePart.values()) {
            if (part.kind() == ThemePart.Kind.OVERLAY) {
                continue;
            }
            Graphic g = find(raw, part, raws);
            if (g != null) {
                parts.put(part, g);
            }
        }
        for (ThemePart[] group : ThemePart.GROUPS) {
            group(raw, group, parts, raws);
        }
        // overlays and the groove follow the theme their canvas comes from
        for (ThemePart part : ThemePart.values()) {
            Graphic canvas = part.kind() == ThemePart.Kind.OVERLAY ? parts.get(part.base()) : null;
            Raw owner = canvas != null ? raws.get(canvas.theme()) : null;
            if (owner != null && owner.overlays.containsKey(part)) {
                overlays.put(part, owner.overlays.get(part));
            }
        }
        Map<ThemePart, List<ThemeAnimation>> animations = new EnumMap<>(ThemePart.class);
        for (ThemePart part : parts.keySet()) {
            Graphic canvas = parts.get(part);
            Raw owner = canvas != null ? raws.get(canvas.theme()) : null;
            if (owner != null && owner.animations.containsKey(part)) {
                animations.put(part, List.copyOf(owner.animations.get(part)));
            }
        }
        Graphic frame = parts.get(ThemePart.ORB_FRAME);
        Raw frameOwner = frame != null ? raws.get(frame.theme()) : raw;
        List<Integer[]> colors = new ArrayList<>();
        for (Raw r : chain(raw, raws)) {
            colors.add(r.colors);
        }
        // "overhangFront" goes with the picture: the entry of the theme it comes from counts
        Set<ThemePart> front = EnumSet.noneOf(ThemePart.class);
        FRONT.forEach((name, files) -> {
            for (ThemePart part : files) {
                Graphic g = parts.get(part);
                Raw owner = g != null ? raws.get(g.theme()) : null;
                if (owner != null && owner.front.contains(name)) {
                    front.add(part);
                }
            }
        });
        behindBelt(raw, parts, raws);
        return new Theme(raw.id, raw.name, raw.author, parts, overlays, frameOwner.rightFrame, frameOwner.rightOverlays, frameOwner.grooveFrom,
                frameOwner.grooveTo, ThemeColors.resolve(colors), raw.layers, front, animations, frameOwner.rightAnimations, frameOwner.frameCells[0],
                frameOwner.frameCells[1]);
    }

    /** The theme, its fallback, the fallback of that ..., "Forge" at the end (unknown fallbacks and circles go to "Forge", as in {@link #find}). */
    private static List<Raw> chain(Raw raw, Map<ResourceLocation, Raw> raws) {
        List<Raw> chain = new ArrayList<>();
        Set<ResourceLocation> visited = new HashSet<>();
        Raw current = raw;
        while (current != null && visited.add(current.id)) {
            chain.add(current);
            if (current.id.equals(FORGE)) {
                break;
            }
            ResourceLocation next = current.fallback != null ? current.fallback : FORGE;
            current = raws.containsKey(next) && !visited.contains(next) ? raws.get(next) : raws.get(FORGE);
        }
        return chain;
    }

    /**
     * Graphics drawn on top of each other must have the same size and offset. If they have not (also when one comes from the fallback
     * theme because it is missing), all of them are taken from the fallback theme, else from its fallback ..., at the end from "Forge".
     */
    private static void group(Raw raw, ThemePart[] group, Map<ThemePart, Graphic> parts, Map<ResourceLocation, Raw> raws) {
        if (fits(group, parts)) {
            return;
        }
        List<String> files = new ArrayList<>();
        for (ThemePart part : group) {
            Graphic g = parts.get(part);
            if (g != null) {
                files.add(part.file() + ".png " + g.describe() + (g.theme().equals(raw.id) ? "" : " (from " + g.theme() + ")"));
            }
        }
        Set<ResourceLocation> visited = new HashSet<>();
        visited.add(raw.id);
        Raw next = raw;
        Map<ThemePart, Graphic> taken = new EnumMap<>(ThemePart.class);
        while (true) {
            ResourceLocation id = next.id.equals(FORGE) ? null : next.fallback != null ? next.fallback : FORGE;
            if (id == null || !raws.containsKey(id) || !visited.add(id)) {
                id = FORGE;
                if (!raws.containsKey(FORGE) || !visited.add(FORGE)) {
                    break;
                }
            }
            next = raws.get(id);
            taken.clear();
            for (ThemePart part : group) {
                Graphic g = find(next, part, raws);
                if (g != null) {
                    taken.put(part, g);
                }
            }
            if (fits(group, taken)) {
                break;
            }
        }
        warn(raw.id, String.join(", ", files) + " are drawn on top of each other and must have the same size and the same place; using all of them from "
                + (next != raw ? next.id : "nowhere"));
        for (ThemePart part : group) {
            if (taken.containsKey(part) && next != raw) {
                parts.put(part, taken.get(part));
            }
        }
    }

    private static boolean fits(ThemePart[] group, Map<ThemePart, Graphic> parts) {
        Graphic first = null;
        for (ThemePart part : group) {
            Graphic g = parts.get(part);
            if (g == null) {
                continue;
            }
            if (first == null) {
                first = g;
            } else if (!first.sameShape(g)) {
                return false;
            }
        }
        return true;
    }

    /** The own graphic, else the one of the fallback theme (and its fallback ...), "Forge" at the end; loops end at "Forge". */
    private static Graphic find(Raw raw, ThemePart part, Map<ResourceLocation, Raw> raws) {
        Set<ResourceLocation> visited = new HashSet<>();
        Raw current = raw;
        while (current != null) {
            Graphic own = current.own.get(part);
            if (own != null) {
                return own;
            }
            if (current.id.equals(FORGE)) {
                return null;
            }
            visited.add(current.id);
            ResourceLocation next = current.fallback != null ? current.fallback : FORGE;
            if (!raws.containsKey(next)) {
                if (ONCE.add(current.id + "/fallback")) {
                    warn(current.id, "its fallback " + next + " is not loaded, using " + FORGE);
                }
                next = FORGE;
            } else if (visited.contains(next)) {
                if (ONCE.add(current.id + "/loop")) {
                    warn(current.id, "the fallbacks go round in a circle (" + current.id + " -> " + next + "), using " + FORGE);
                }
                next = FORGE;
                if (visited.contains(FORGE)) {
                    return null;
                }
            }
            current = raws.get(next);
        }
        return null;
    }
}
