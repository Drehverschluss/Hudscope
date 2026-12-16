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
import java.util.Collections;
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
 * {@code scale} 1, else the theme does not exist. Every graphic that is there must be a readable PNG at least as large as its place
 * (box), with the box inside it at its offset; the orb frame must leave the glass free above the claw zone and the groove free between
 * the angles of its {@code groove}. A graphic that fails is replaced by the one of the {@code fallback} theme ("Forge" if it names none),
 * with one warning in the log; a missing one too, without a warning. Graphics drawn on top of each other ({@link ThemePart#GROUPS})
 * must have the same size and offset, else the whole group comes from the fallback theme. A graphic that covers what the code draws in
 * its box ({@link ThemePart#contentArea}) only gets a warning. Overlays (Cold Sweat) always come from the theme of their canvas, and only
 * from the same resource pack as the canvas picture (a pack that replaces only the belt of a theme gets no frost on it). Missing colours
 * come from the fallback theme like the graphics.
 * The warnings of the last load are kept per theme for {@code /hudscope themes} ({@link #report}).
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
    /** In the area the code draws on, this many pixels in each corner may be covered (rivets, corner pieces). */
    private static final int CONTENT_CORNER = 3;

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
     */
    public record Found(ResourceLocation id, String name, String author, String pack, boolean loaded, List<String> messages) {}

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

    /** Resources reloaded (F3+T, start): reads every theme again. Never throws. */
    public static void reload(ResourceManager manager) {
        long start = System.nanoTime();
        Map<ResourceLocation, Raw> raws = new LinkedHashMap<>();
        Map<ResourceLocation, Found> folders = new LinkedHashMap<>();
        MESSAGES.clear();
        ONCE.clear();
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
                    folders.put(id, new Found(id, id.getPath(), "", files.get(file).sourcePackId(), false, List.of()));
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
            folders.put(id, new Found(id, raw.name, raw.author, raw.pack, loaded.containsKey(id), List.of()));
        }
        List<ResourceLocation> ids = new ArrayList<>(folders.keySet());
        ids.sort(ORDER);
        Map<ResourceLocation, Found> report = new LinkedHashMap<>();
        for (ResourceLocation id : ids) {
            Found f = folders.get(id);
            report.put(id, new Found(f.id(), f.name(), f.author(), f.pack(), f.loaded(), List.copyOf(MESSAGES.getOrDefault(id, List.of()))));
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
            if (scale == null || scale != 1) {
                warn(raw.id, "theme.json has \"scale\": " + json.get("scale") + ", this Hudscope only draws themes with scale 1; the theme is not loaded");
                return null;
            }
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
        unknown.removeAll(List.of("format", "name", "author", "scale", "belt", "beltFlat", "orbFrame", "offsets", "groove", "colors", "fallback", "_comment"));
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
        for (ThemePart part : raw.offsets.keySet()) {
            if (manager.getResource(raw.location(part.file())).isEmpty()) {
                warn(raw.id, "theme.json: \"offsets\" has \"" + part.file() + "\", but the theme has no " + part.file() + ".png; that offset is not used");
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
        try (InputStream in = resource.get().open(); NativeImage image = NativeImage.read(in)) {
            int w = image.getWidth();
            int h = image.getHeight();
            int[] given = raw.offset(part);
            // without an offset the box is in the middle of the picture
            int[] offset = given != null ? given : new int[] {-((w - part.width()) / 2), -((h - part.height()) / 2)};
            // a right frame of its own sits where the mirror image of the left canvas would be
            int x = right ? part.width() - offset[0] - w : offset[0];
            int y = offset[1];
            String problem = null;
            if (x > 0 || y > 0 || x + w < part.width() || y + h < part.height()) {
                problem = w < part.width() || h < part.height()
                        ? "is " + w + " x " + h + ", smaller than its place of " + part.width() + " x " + part.height()
                        : "is " + w + " x " + h + " with its place at " + -x + "," + -y + (given != null ? " (offset " + x + "," + y + " in the theme.json)"
                                : " (in the middle, no offset in the theme.json)") + "; the whole place of " + part.width() + " x " + part.height()
                                + " must be inside the picture";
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
            String covers = covers(pixels, w, h, x, y, part);
            if (covers != null) {
                warn(raw.id, file + ".png " + covers + "; used anyway");
            }
            boolean keep = part == ThemePart.LEVEL_MEDALLION_RING || part == ThemePart.LEVEL_MEDALLION_FILL || part == ThemePart.LEVEL_MEDALLION_FILL_TOP;
            return new Graphic(location, w, h, x, y, part.width(), part.height(), raw.id, edges(pixels, w, h, x, y, part), keep ? pixels : null);
        } catch (Exception e) {
            warn(raw.id, file + ".png cannot be read (" + e + "); using the one of " + fallbackOf(raw));
            return null;
        }
    }

    /**
     * An overlay of a canvas; null if it is missing or comes from another resource pack than the canvas picture (a pack that replaces
     * only the canvas of a theme: the overlays of the theme do not fit it), both quietly, or if it is broken (warning).
     */
    private static Graphic overlay(ResourceManager manager, Raw raw, ThemePart part, String file, Graphic canvas) {
        ResourceLocation location = raw.location(file);
        Optional<Resource> resource = manager.getResource(location);
        Optional<Resource> canvasResource = manager.getResource(canvas.texture());
        if (resource.isEmpty() || canvasResource.isEmpty() || !resource.get().sourcePackId().equals(canvasResource.get().sourcePackId())) {
            return null;
        }
        try (InputStream in = resource.get().open(); NativeImage image = NativeImage.read(in)) {
            int wanted = canvas.height() * part.stages();
            if (image.getWidth() != canvas.width() || image.getHeight() != wanted) {
                warn(raw.id, file + ".png is " + image.getWidth() + " x " + image.getHeight() + ", must be " + canvas.width() + " x " + wanted
                        + " (as wide as its graphic, " + part.stages() + " times as high); no " + part.name().toLowerCase(Locale.ROOT) + " effect");
                return null;
            }
            return new Graphic(location, image.getWidth(), image.getHeight(), canvas.x(), canvas.y(), canvas.boxWidth(), canvas.boxHeight(), raw.id,
                    Graphic.Edges.NONE, null);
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

    /**
     * Pixels with any alpha in the area the code draws on under or in this graphic ({@link ThemePart#contentArea}), apart from
     * {@link #CONTENT_CORNER} pixels in each corner. null: none.
     */
    static String covers(int[] pixels, int w, int h, int x, int y, ThemePart part) {
        int[] area = part.contentArea();
        if (area == null) {
            return null;
        }
        int count = 0;
        String first = null;
        for (int by = area[1]; by < area[1] + area[3]; by++) {
            for (int bx = area[0]; bx < area[0] + area[2]; bx++) {
                boolean cornerX = bx < area[0] + CONTENT_CORNER || bx >= area[0] + area[2] - CONTENT_CORNER;
                boolean cornerY = by < area[1] + CONTENT_CORNER || by >= area[1] + area[3] - CONTENT_CORNER;
                int px = bx - x;
                int py = by - y;
                if (cornerX && cornerY || px < 0 || py < 0 || px >= w || py >= h || pixels[py * w + px] >>> 24 == 0) {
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
        Graphic frame = parts.get(ThemePart.ORB_FRAME);
        Raw frameOwner = frame != null ? raws.get(frame.theme()) : raw;
        List<Integer[]> colors = new ArrayList<>();
        for (Raw r : chain(raw, raws)) {
            colors.add(r.colors);
        }
        return new Theme(raw.id, raw.name, raw.author, parts, overlays, frameOwner.rightFrame, frameOwner.rightOverlays, frameOwner.grooveFrom,
                frameOwner.grooveTo, ThemeColors.resolve(colors));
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
