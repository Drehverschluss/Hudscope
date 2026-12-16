package com.drehverschluss.hudscope.theme;

import com.drehverschluss.hudscope.Constants;
import com.drehverschluss.hudscope.config.ConfigValues;
import com.drehverschluss.hudscope.config.HudscopeConfig;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.platform.NativeImage;
import java.io.InputStream;
import java.io.Reader;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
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
import net.minecraft.resources.ResourceLocation;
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
 * {@code scale} 1, else the theme does not exist. Every graphic that is there must be a readable PNG of the right size (belt, flat belt and
 * orb frame may be larger, with their offset); the orb frame must leave the glass free above the claw zone and the groove free between
 * the angles of its {@code groove}. A graphic that fails is replaced by the one of the {@code fallback} theme ("Forge" if it names none),
 * with one warning in the log; a missing one too, without a warning. Overlays (Cold Sweat) always come from the theme of their canvas.
 * <p>
 * <b>Which:</b> {@code theme.default}, or with {@code theme.byDimension} the theme of the current dimension in {@code theme.dimensions}.
 * An id that is not loaded shows "Forge", with one warning in the log and one yellow chat line per game.
 */
public final class ThemeManager {
    public static final ResourceLocation FORGE = ResourceLocation.fromNamespaceAndPath(Constants.MOD_ID, "forge");
    public static final String FOLDER = "hudscope_themes";
    public static final int FORMAT = 1;
    /** Glass pixels this many rows or more below the middle of the orb are the claw zone; above it the glass must be free. */
    public static final int CLAW_ROWS = 5;

    /** Until the first resource reload: no graphics, the colours of 0.2.0. */
    private static final Theme NONE = new Theme(FORGE, "Forge", "", Map.of(), Map.of(), null, Map.of(), Theme.FORGE_GROOVE_FROM, Theme.FORGE_GROOVE_TO,
            ThemeColors.FORGE);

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
    private static final Queue<Component> CHAT = new ConcurrentLinkedQueue<>();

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

    /** Decorations beyond the boxes of belt and orb frame are drawn (config {@code theme.decorations}). */
    public static boolean decorations() {
        return HudscopeConfig.themeDecorations();
    }

    /** How far the belt (with or without the skill row) of the active theme reaches beyond its box; nothing without decorations. */
    public static Graphic.Edges beltEdges(boolean skillRow) {
        return decorations() ? active().edges(skillRow ? ThemePart.BELT : ThemePart.BELT_FLAT) : Graphic.Edges.NONE;
    }

    /** The same for the left orb frame (the right one is its mirror image). */
    public static Graphic.Edges orbEdges() {
        return decorations() ? active().edges(ThemePart.ORB_FRAME) : Graphic.Edges.NONE;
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
        if (WARNED.add(wanted)) {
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

    // ------------------------------------------------------------------------------------------------ loading

    /** What one {@code theme.json} says, and the graphics of its own folder that passed the checks. */
    private static final class Raw {
        final ResourceLocation id;
        String name;
        String author = "";
        int[] belt = {0, 0};
        int[] beltFlat;
        int[] orbFrame = {0, 0};
        String right;
        float grooveFrom = Theme.FORGE_GROOVE_FROM;
        float grooveTo = Theme.FORGE_GROOVE_TO;
        ThemeColors colors = ThemeColors.FORGE;
        ResourceLocation fallback;
        final Map<ThemePart, Graphic> own = new EnumMap<>(ThemePart.class);
        final Map<ThemePart, Graphic> overlays = new EnumMap<>(ThemePart.class);
        final Map<ThemePart, Graphic> rightOverlays = new EnumMap<>(ThemePart.class);
        Graphic rightFrame;

        Raw(ResourceLocation id) {
            this.id = id;
            this.name = id.getPath();
        }

        int[] offset(ThemePart part) {
            return switch (part) {
                case BELT -> belt;
                case BELT_FLAT -> beltFlat != null ? beltFlat : belt;
                case ORB_FRAME -> orbFrame;
                default -> new int[] {0, 0};
            };
        }

        String file(String name) {
            return FOLDER + "/" + id.getPath() + "/" + name + ".png";
        }

        ResourceLocation location(String name) {
            return ResourceLocation.fromNamespaceAndPath(id.getNamespace(), file(name));
        }
    }

    /** Resources reloaded (F3+T, start): reads every theme again. Never throws. */
    public static void reload(ResourceManager manager) {
        long start = System.nanoTime();
        Map<ResourceLocation, Raw> raws = new LinkedHashMap<>();
        try {
            Map<ResourceLocation, Resource> found = manager.listResources(FOLDER, path -> path.getPath().endsWith("/theme.json"));
            List<ResourceLocation> files = new ArrayList<>(found.keySet());
            files.sort(Comparator.comparing(ResourceLocation::toString));
            for (ResourceLocation file : files) {
                Raw raw = readJson(file, found.get(file));
                if (raw != null) {
                    raws.put(raw.id, raw);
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
        order.sort(Comparator.comparing((ResourceLocation id) -> !id.equals(FORGE)).thenComparing(id -> !id.getNamespace().equals(Constants.MOD_ID))
                .thenComparing(ResourceLocation::toString));
        for (ResourceLocation id : order) {
            try {
                loaded.put(id, resolve(raws.get(id), raws));
            } catch (RuntimeException e) {
                Constants.LOG.warn("Hudscope theme {}: cannot be put together, it is not loaded", id, e);
            }
        }
        themes = java.util.Collections.unmodifiableMap(loaded);
        generation++;
        Constants.LOG.info("Hudscope: {} theme(s) loaded in {} ms: {}", loaded.size(), (System.nanoTime() - start) / 1_000_000,
                String.join(", ", loaded.values().stream().map(t -> t.id() + " (" + t.name() + ")").toList()));
    }

    private static void warn(ResourceLocation theme, String what) {
        Constants.LOG.warn("Hudscope theme {}: {}", theme, what);
    }

    /** null: the theme does not exist (warning in the log). */
    private static Raw readJson(ResourceLocation file, Resource resource) {
        String path = file.getPath();
        String folder = path.substring(FOLDER.length() + 1, path.length() - "/theme.json".length());
        if (folder.isEmpty() || folder.contains("/") || !ResourceLocation.isValidPath(folder)) {
            Constants.LOG.warn("Hudscope: {} is not in a folder assets/<namespace>/{}/<id>/ directly, ignored", file, FOLDER);
            return null;
        }
        Raw raw = new Raw(ResourceLocation.fromNamespaceAndPath(file.getNamespace(), folder));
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
            if (scale == null || scale != 1) {
                warn(raw.id, "theme.json has \"scale\": " + json.get("scale") + ", this Hudscope only draws themes with scale 1; the theme is not loaded");
                return null;
            }
        }
        raw.name = string(json, "name", raw.id.getPath(), problems);
        raw.author = string(json, "author", "", problems);
        raw.belt = offset(json, "belt", raw.belt, problems);
        raw.beltFlat = json.has("beltFlat") ? offset(json, "beltFlat", raw.belt, problems) : null;
        raw.orbFrame = offset(json, "orbFrame", raw.orbFrame, problems);
        if (json.has("orbFrame") && json.get("orbFrame").isJsonObject() && json.getAsJsonObject("orbFrame").has("right")) {
            String right = string(json.getAsJsonObject("orbFrame"), "right", "mirror", problems);
            raw.right = right.equals("mirror") ? null : right.endsWith(".png") ? right.substring(0, right.length() - 4) : right;
            if (raw.right != null && !ResourceLocation.isValidPath(raw.right)) {
                problems.add("orbFrame.right = \"" + right + "\" is neither \"mirror\" nor a file name, using the mirror image");
                raw.right = null;
            }
        }
        if (json.has("groove")) {
            JsonElement groove = json.get("groove");
            Double from = groove.isJsonObject() ? number(groove.getAsJsonObject().get("from")) : null;
            Double to = groove.isJsonObject() ? number(groove.getAsJsonObject().get("to")) : null;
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
        unknown.removeAll(List.of("format", "name", "author", "scale", "belt", "beltFlat", "orbFrame", "groove", "colors", "fallback", "_comment"));
        if (!unknown.isEmpty()) {
            problems.add("unknown keys " + unknown);
        }
        problems.forEach(p -> warn(raw.id, "theme.json: " + p));
        return raw;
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

    private static int[] offset(JsonObject json, String key, int[] otherwise, List<String> problems) {
        JsonElement e = json.get(key);
        if (e == null) {
            return otherwise;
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
    }

    /** null: missing (quietly) or failed a check (warning). */
    private static Graphic graphic(ResourceManager manager, Raw raw, ThemePart part, String file, boolean right) {
        ResourceLocation location = raw.location(file);
        Optional<Resource> resource = manager.getResource(location);
        if (resource.isEmpty()) {
            if (right) {
                warn(raw.id, file + ".png (orbFrame.right) is missing, using the mirror image");
            }
            return null;
        }
        int[] offset = raw.offset(part);
        try (InputStream in = resource.get().open(); NativeImage image = NativeImage.read(in)) {
            int w = image.getWidth();
            int h = image.getHeight();
            // a right frame of its own sits where the mirror image of the left canvas would be
            int x = right ? part.width() - offset[0] - w : offset[0];
            int y = offset[1];
            String problem = null;
            if (part.kind() == ThemePart.Kind.FIXED && (w != part.width() || h != part.height())) {
                problem = "is " + w + " x " + h + ", must be " + part.width() + " x " + part.height();
            } else if (part.kind() == ThemePart.Kind.CANVAS && (x > 0 || y > 0 || x + w < part.width() || y + h < part.height())) {
                problem = "is " + w + " x " + h + " with its box at " + -x + "," + -y + " (offset " + x + "," + y + " in the theme.json), it must contain the whole "
                        + part.width() + " x " + part.height() + " box";
            }
            int[] pixels = new int[w * h];
            for (int py = 0; py < h; py++) {
                for (int px = 0; px < w; px++) {
                    int abgr = image.getPixelRGBA(px, py);
                    pixels[py * w + px] = abgr & 0xFF00FF00 | (abgr & 0xFF) << 16 | abgr >> 16 & 0xFF;
                }
            }
            if (problem == null && part == ThemePart.ORB_FRAME) {
                problem = glass(pixels, w, h, x, y, right, raw.grooveFrom, raw.grooveTo);
            }
            if (problem != null) {
                warn(raw.id, file + ".png " + problem + "; using the one of " + fallbackOf(raw));
                return null;
            }
            boolean keep = part == ThemePart.LEVEL_MEDALLION_RING || part == ThemePart.LEVEL_MEDALLION_FILL || part == ThemePart.LEVEL_MEDALLION_FILL_TOP;
            Graphic.Edges edges = part.kind() == ThemePart.Kind.CANVAS ? edges(pixels, w, h, x, y, part) : Graphic.Edges.NONE;
            return new Graphic(location, w, h, x, y, raw.id, edges, keep ? pixels : null);
        } catch (Exception e) {
            warn(raw.id, file + ".png cannot be read (" + e + "); using the one of " + fallbackOf(raw));
            return null;
        }
    }

    private static Graphic overlay(ResourceManager manager, Raw raw, ThemePart part, String file, Graphic canvas) {
        ResourceLocation location = raw.location(file);
        Optional<Resource> resource = manager.getResource(location);
        if (resource.isEmpty()) {
            return null;
        }
        try (InputStream in = resource.get().open(); NativeImage image = NativeImage.read(in)) {
            int wanted = canvas.height() * part.stages();
            if (image.getWidth() != canvas.width() || image.getHeight() != wanted) {
                warn(raw.id, file + ".png is " + image.getWidth() + " x " + image.getHeight() + ", must be " + canvas.width() + " x " + wanted
                        + " (as wide as its graphic, " + part.stages() + " times as high); no " + part.name().toLowerCase(Locale.ROOT) + " effect");
                return null;
            }
            return new Graphic(location, image.getWidth(), image.getHeight(), canvas.x(), canvas.y(), raw.id, Graphic.Edges.NONE, null);
        } catch (Exception e) {
            warn(raw.id, file + ".png cannot be read (" + e + "); no " + part.name().toLowerCase(Locale.ROOT) + " effect");
            return null;
        }
    }

    private static String fallbackOf(Raw raw) {
        return raw.id.equals(FORGE) ? "nothing (Forge has no fallback)" : String.valueOf(raw.fallback != null ? raw.fallback : FORGE);
    }

    /**
     * The glass and the groove of an orb frame must be free: no pixel with any alpha in the glass (r < 27.5 around the middle of pixel
     * 40,40 of the box) above the claw zone, and none in the groove (r 31.5 to 35.5) between {@code from} and {@code to} degrees on the
     * outer side. null: fine.
     *
     * @param right the frame of the right orb: its outer side is the right one
     */
    static String glass(int[] pixels, int w, int h, int x, int y, boolean right, float from, float to) {
        int glass = 0;
        int groove = 0;
        String firstGlass = null;
        String firstGroove = null;
        for (int py = 0; py < h; py++) {
            for (int px = 0; px < w; px++) {
                if (pixels[py * w + px] >>> 24 == 0) {
                    continue;
                }
                int dx = px + x - 40;
                int dy = py + y - 40;
                float d2 = dx * dx + dy * dy;
                if (d2 < 756.25f && dy < CLAW_ROWS) {
                    glass++;
                    if (firstGlass == null) {
                        firstGlass = (px + x) + "," + (py + y);
                    }
                } else if (d2 > 992.25f && d2 < 1260.25f) {
                    float angle = (float) Math.toDegrees(Math.atan2(right ? dx : -dx, dy));
                    if (angle >= from && angle <= to) {
                        groove++;
                        if (firstGroove == null) {
                            firstGroove = (px + x) + "," + (py + y);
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
            parts.add(groove + " pixel(s) in the groove (r 31.5 to 35.5, " + from + " to " + to + " degrees), first at " + firstGroove);
        }
        return "covers the liquid: " + String.join("; ", parts) + " (box coordinates); they must be fully transparent";
    }

    /** Bounding box of the pixels with any alpha, beyond the box. */
    private static Graphic.Edges edges(int[] pixels, int w, int h, int x, int y, ThemePart part) {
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
        return new Graphic.Edges(Math.max(0, -(minY + y)), Math.max(0, maxY + y + 1 - part.height()), Math.max(0, -(minX + x)),
                Math.max(0, maxX + x + 1 - part.width()));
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
        // overlays and the groove follow the theme their canvas comes from
        for (ThemePart part : ThemePart.values()) {
            Graphic canvas = part.kind() == ThemePart.Kind.OVERLAY ? parts.get(part.base()) : null;
            Raw owner = canvas != null ? raws.get(canvas.theme()) : null;
            if (owner != null && owner.overlays.containsKey(part)) {
                overlays.put(part, owner.overlays.get(part));
            }
        }
        Graphic frame = parts.get(ThemePart.ORB_FRAME);
        Raw frameOwner = frame != null ? raws.get(frame.theme()) : raw;
        return new Theme(raw.id, raw.name, raw.author, parts, overlays, frameOwner.rightFrame, frameOwner.rightOverlays, frameOwner.grooveFrom,
                frameOwner.grooveTo, raw.colors);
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
                if (WARNED.add(ResourceLocation.fromNamespaceAndPath(current.id.getNamespace(), current.id.getPath() + "/fallback"))) {
                    warn(current.id, "its fallback " + next + " is not loaded, using " + FORGE);
                }
                next = FORGE;
            } else if (visited.contains(next)) {
                if (WARNED.add(ResourceLocation.fromNamespaceAndPath(current.id.getNamespace(), current.id.getPath() + "/loop"))) {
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
