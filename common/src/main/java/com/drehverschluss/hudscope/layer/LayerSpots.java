package com.drehverschluss.hudscope.layer;

import com.drehverschluss.hudscope.Constants;
import com.drehverschluss.hudscope.platform.Services;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;

/**
 * Where the HUD layers were seen last, so the layout editor can also show those that are not there right now. Kept in
 * {@code config/hudscope/seen_layers.json}, with pictures of them ({@link LayerPicture}) in the folder {@code seen_layers} beside it. Both only
 * remember, without them the layers are simply not known until they show up again.
 */
public final class LayerSpots {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final String NOTE = "Where Hudscope saw the HUD layers of the game and other mods last, for the layout editor. Not a setting, may be deleted.";
    /** A place nothing was drawn at in so many looks while the layer was somewhere else is forgotten (ten minutes). */
    private static final int FORGET = 600;
    private static final int MOST_PLACES = 6;
    /** Looks between two pictures of a layer that is always there. */
    private static final int PICTURE_EVERY = 30;
    /** So many looks after a layer shows up it may still be fading in. */
    private static final int FADING = 5;
    private static final double SOLID = 0.98;
    /** Less solid than this is no picture. */
    private static final double FAINT = 0.15;
    private static final Pattern PICTURE_NAME = Pattern.compile("[a-z0-9_.-]+\\.png");

    /** One place a layer was seen at, as an offset like {@link LayerSpot#box()}. */
    private static final class Place {
        LayerBox box;
        int missed;
        /** How it looked; null: nobody knows. */
        LayerPicture picture;
        /** The picture is from before the last change. */
        boolean old;

        Place(LayerBox box) {
            this.box = box;
        }
    }

    private static final class Seen {
        double shareX;
        double shareY;
        boolean followsBars;
        int leftHeight;
        int rightHeight;
        boolean wholeScreen;
        final List<Place> places = new ArrayList<>();
        /** Looked at in this session, since the editor was opened last. */
        boolean measured;
        boolean visible;
        /** Looks since it showed up or changed, and since the last picture. */
        int looks;
        int sincePicture;
    }

    private static final Map<ResourceLocation, Seen> SEEN = new HashMap<>();
    /** Those that show an example in the layout editor right now ({@link LayerSamples}): what is seen of it is only good for that. */
    private static final Map<ResourceLocation, Seen> EXAMPLES = new HashMap<>();
    private static boolean changed;

    private LayerSpots() {}

    private static Seen seen(ResourceLocation id) {
        Seen example = EXAMPLES.get(id);
        return example != null ? example : SEEN.get(id);
    }

    /** The layer shows an example from now on, or what is really there again. */
    static void example(ResourceLocation id, boolean on) {
        if (!on) {
            EXAMPLES.remove(id);
        } else if (!EXAMPLES.containsKey(id)) {
            EXAMPLES.put(id, new Seen());
        }
    }

    /** The layout editor closes. */
    public static void noExamples() {
        EXAMPLES.clear();
    }

    /** All places of the layer together; null: nobody has seen it yet. */
    public static LayerSpot spot(ResourceLocation id) {
        Seen seen = seen(id);
        if (seen == null || seen.places.isEmpty()) {
            return null;
        }
        LayerBox all = null;
        for (Place place : seen.places) {
            all = all == null ? place.box : all.around(place.box);
        }
        return new LayerSpot(seen.shareX, seen.shareY, all, seen.followsBars, seen.leftHeight, seen.rightHeight);
    }

    /** It was drawn at the last look. */
    public static boolean visible(ResourceLocation id) {
        Seen seen = seen(id);
        return seen != null && seen.visible;
    }

    /** Hidden, so nobody looks at it. */
    public static void hidden(ResourceLocation id) {
        Seen seen = seen(id);
        if (seen != null) {
            seen.visible = false;
        }
    }

    /** It covers the whole screen, so moving it makes no sense. */
    public static boolean wholeScreen(ResourceLocation id) {
        Seen seen = SEEN.get(id);
        return seen != null && seen.wholeScreen;
    }

    /** What the layer hangs on has not been measured yet. */
    public static boolean unmeasured(ResourceLocation id) {
        Seen seen = seen(id);
        return seen == null || !seen.measured;
    }

    /** The next look should also record the layer: it is new or changed, or its picture is old. */
    public static boolean wantsPicture(ResourceLocation id) {
        if (LayerPicture.failed() || EXAMPLES.containsKey(id)) {
            return false;
        }
        Seen seen = SEEN.get(id);
        if (seen == null || seen.wholeScreen) {
            return false;
        }
        return !seen.visible || seen.sincePicture >= PICTURE_EVERY || seen.places.stream().anyMatch(place -> place.missed == 0
                && (place.picture == null || place.old || seen.looks < FADING && place.picture.alpha < SOLID));
    }

    /** Draws how the layer looked last at its places; {@code to} is the box all of them are in now. @return false: nobody knows how it looked */
    public static boolean draw(GuiGraphics g, ResourceLocation id, LayerBox to, int width, int height, double solid) {
        Seen seen = seen(id);
        LayerSpot spot = spot(id);
        if (seen == null || spot == null) {
            return false;
        }
        LayerBox from = spot.on(width, height);
        double scale = to.width() / from.width();
        double gui = Minecraft.getInstance().getWindow().getGuiScale();
        boolean any = false;
        for (Place place : seen.places) {
            if (place.picture != null && place.picture.ready()) {
                LayerBox b = place.picture.box.moved(seen.shareX * width, seen.shareY * height);
                double left = Math.round((to.left() + (b.left() - from.left()) * scale) * gui) / gui;
                double top = Math.round((to.top() + (b.top() - from.top()) * scale) * gui) / gui;
                place.picture.draw(g, new LayerBox(left, top, left + b.width() * scale, top + b.height() * scale), solid);
                any = true;
            }
        }
        return any;
    }

    /** The resources were reloaded: pictures nobody has looked at yet are lost. */
    public static void reloaded() {
        SEEN.values().forEach(seen -> seen.places.forEach(place -> {
            if (place.picture != null) {
                place.picture.reloaded();
            }
        }));
    }

    /** Measure all of them again, the settings of a mod may have changed. */
    public static void measureAgain() {
        SEEN.values().forEach(seen -> seen.measured = false);
    }

    /** What the layer hangs on. */
    public static void measured(ResourceLocation id, double shareX, double shareY, boolean followsBars) {
        Seen seen = seen(id);
        if (seen == null) {
            seen = new Seen();
            SEEN.put(id, seen);
        }
        if (seen.shareX != shareX || seen.shareY != shareY) {
            // the places were counted from somewhere else
            seen.places.forEach(LayerSpots::forget);
            seen.places.clear();
        }
        seen.shareX = shareX;
        seen.shareY = shareY;
        seen.followsBars = followsBars;
        seen.measured = true;
        changed = true;
    }

    /**
     * One look at a layer.
     *
     * @param boxes where it was drawn, as its mod does it; empty: not at all
     * @param shots what was there, one for each box; empty: not recorded
     */
    public static void look(ResourceLocation id, List<LayerBox> boxes, List<LayerShot> shots, int width, int height, int leftHeight, int rightHeight) {
        Seen seen = seen(id);
        if (seen == null || boxes.isEmpty()) {
            if (seen != null) {
                seen.visible = false;
            }
            return;
        }
        LayerBox all = boxes.getFirst();
        for (LayerBox box : boxes) {
            all = all.around(box);
        }
        seen.wholeScreen = all.width() >= width * 0.95 && all.height() >= height * 0.95;
        boolean stayed = seen.visible;
        seen.visible = true;
        seen.leftHeight = leftHeight;
        seen.rightHeight = rightHeight;
        List<Place> now = new ArrayList<>();
        for (int i = 0; i < boxes.size(); i++) {
            Place place = new Place(boxes.get(i).moved(-seen.shareX * width, -seen.shareY * height));
            LayerShot shot = i < shots.size() ? shots.get(i) : null;
            if (shot != null && shot.alpha >= FAINT) {
                place.picture = new LayerPicture(shot.box.moved(-seen.shareX * width, -seen.shareY * height), shot.alpha, shot.recording, shot.recorded);
                changed = true;
            }
            now.add(place);
        }
        boolean another = !stayed || now.stream().anyMatch(p -> seen.places.stream().noneMatch(old -> old.missed == 0 && p.box.equals(old.box)));
        seen.looks = another ? 0 : seen.looks + 1;
        seen.sincePicture = !shots.isEmpty() ? 0 : seen.sincePicture + 1;
        List<Place> next = new ArrayList<>(now);
        for (Place old : seen.places) {
            old.missed++;
            Place same = now.stream().filter(p -> p.box.near(old.box, 0)).findFirst().orElse(null);
            if (old.missed > FORGET || same != null) {
                keepBetter(old, same, seen.looks);
                continue;
            }
            // there a moment ago and now, just as large, elsewhere: it was moved. Else the layer has several places, like the titles for a
            // dimension and for a biome
            Place moved = stayed && old.missed == 1 ? now.stream().filter(p -> sameSize(p.box, old.box)).findFirst().orElse(null) : null;
            if (moved == null) {
                next.add(old);
            } else {
                keepBetter(old, moved, seen.looks);
            }
        }
        while (next.size() > MOST_PLACES) {
            forget(next.removeLast());
        }
        changed = changed || !same(seen.places, next);
        seen.places.clear();
        seen.places.addAll(next);
    }

    /**
     * The old place is gone; the one that is there instead keeps its picture if it has none itself or a fainter one: then it is fading. If
     * something else is shown there now, that counts only for the first looks.
     */
    private static void keepBetter(Place old, Place instead, int looks) {
        if (instead != null && old.picture != null
                && (instead.picture == null || (looks < FADING || !old.old) && instead.picture.alpha < old.picture.alpha - 0.02)) {
            LayerPicture faint = instead.picture;
            instead.picture = old.picture;
            instead.old = old.old || faint != null && looks < FADING || !instead.box.equals(old.box);
            if (!instead.box.near(old.box, 0)) {
                instead.picture.box = instead.picture.box.moved(instead.box.left() - old.box.left(), instead.box.top() - old.box.top());
            }
            old.picture = faint;
        }
        forget(old);
    }

    private static void forget(Place place) {
        if (place.picture != null) {
            place.picture.close();
            place.picture = null;
        }
    }

    private static boolean sameSize(LayerBox a, LayerBox b) {
        return Math.abs(a.width() - b.width()) <= 1 && Math.abs(a.height() - b.height()) <= 1;
    }

    private static boolean same(List<Place> a, List<Place> b) {
        if (a.size() != b.size()) {
            return false;
        }
        for (int i = 0; i < a.size(); i++) {
            if (!a.get(i).box.equals(b.get(i).box)) {
                return false;
            }
        }
        return true;
    }

    // ------------------------------------------------------------------------------------------------ file

    private static Path path() {
        return Services.PLATFORM.getConfigDir().resolve(Constants.MOD_ID).resolve("seen_layers.json");
    }

    public static void load() {
        SEEN.clear();
        Path path = path();
        if (!Files.exists(path)) {
            return;
        }
        try {
            JsonObject layers = GSON.fromJson(Files.readString(path, StandardCharsets.UTF_8), JsonObject.class).getAsJsonObject("layers");
            for (Map.Entry<String, JsonElement> entry : layers.entrySet()) {
                ResourceLocation id = ResourceLocation.tryParse(entry.getKey());
                if (id != null) {
                    SEEN.put(id, read(entry.getValue().getAsJsonObject()));
                }
            }
        } catch (IOException | RuntimeException e) {
            // only a memory: start again
            SEEN.clear();
            Constants.LOG.info("Hudscope: {} is not usable, starting a new one ({})", path.getFileName(), e.toString());
        }
    }

    private static Seen read(JsonObject o) {
        Seen seen = new Seen();
        JsonArray share = o.getAsJsonArray("share");
        seen.shareX = share.get(0).getAsDouble();
        seen.shareY = share.get(1).getAsDouble();
        if (o.has("heights")) {
            seen.followsBars = true;
            seen.leftHeight = o.getAsJsonArray("heights").get(0).getAsInt();
            seen.rightHeight = o.getAsJsonArray("heights").get(1).getAsInt();
        }
        seen.wholeScreen = o.has("wholeScreen") && o.get("wholeScreen").getAsBoolean();
        for (JsonElement place : o.getAsJsonArray("places")) {
            seen.places.add(new Place(box(place.getAsJsonArray())));
        }
        if (o.has("pictures")) {
            for (JsonElement picture : o.getAsJsonArray("pictures")) {
                JsonObject p = picture.getAsJsonObject();
                String file = p.get("file").getAsString();
                int place = p.get("place").getAsInt();
                if (PICTURE_NAME.matcher(file).matches() && place >= 0 && place < seen.places.size()) {
                    seen.places.get(place).picture = new LayerPicture(box(p.getAsJsonArray("box")), p.get("alpha").getAsDouble(), pictures().resolve(file));
                }
            }
        }
        return seen;
    }

    private static LayerBox box(JsonArray b) {
        return new LayerBox(b.get(0).getAsDouble(), b.get(1).getAsDouble(), b.get(2).getAsDouble(), b.get(3).getAsDouble());
    }

    private static JsonArray array(LayerBox box) {
        JsonArray b = new JsonArray();
        for (double v : new double[] {box.left(), box.top(), box.right(), box.bottom()}) {
            b.add(Math.round(v * 100) / 100.0);
        }
        return b;
    }

    private static Path pictures() {
        return path().resolveSibling("seen_layers");
    }

    /**
     * Writes the new pictures of a layer, those nobody has looked at yet are made now.
     *
     * @param used the files that are still needed
     */
    private static JsonArray writePictures(ResourceLocation id, Seen seen, Set<Path> used) {
        JsonArray pictures = new JsonArray();
        // first those that have a file, so no new one takes its name
        for (Place place : seen.places) {
            if (place.picture != null && place.picture.file() != null) {
                used.add(place.picture.file());
            }
        }
        for (int i = 0; i < seen.places.size(); i++) {
            LayerPicture picture = seen.places.get(i).picture;
            if (picture == null) {
                continue;
            }
            try {
                if (picture.file() == null) {
                    int n = 0;
                    Path file;
                    do {
                        file = pictures().resolve(id.toString().replace(':', '.').replace('/', '.') + "." + n++ + ".png");
                    } while (used.contains(file));
                    if (!picture.write(file)) {
                        continue;
                    }
                    used.add(file);
                }
                JsonObject p = new JsonObject();
                p.addProperty("place", i);
                p.addProperty("file", picture.file().getFileName().toString());
                p.addProperty("alpha", Math.round(picture.alpha * 100) / 100.0);
                p.add("box", array(picture.box));
                pictures.add(p);
            } catch (IOException e) {
                Constants.LOG.warn("Hudscope: cannot write a picture of the HUD layer {}", id, e);
            }
        }
        return pictures;
    }

    /** Pictures of places that are gone. */
    private static void cleanPictures(Set<Path> used) {
        if (!Files.isDirectory(pictures())) {
            return;
        }
        try (Stream<Path> files = Files.list(pictures())) {
            for (Path file : files.filter(f -> PICTURE_NAME.matcher(f.getFileName().toString()).matches() && !used.contains(f)).toList()) {
                Files.deleteIfExists(file);
            }
        } catch (IOException e) {
            Constants.LOG.info("Hudscope: cannot tidy up {} ({})", pictures(), e.toString());
        }
    }

    /** Writes the file if there is something new. */
    public static void save() {
        if (!changed) {
            return;
        }
        changed = false;
        JsonObject layers = new JsonObject();
        Set<Path> used = new HashSet<>();
        new TreeMap<>(SEEN).forEach((id, seen) -> {
            JsonObject o = new JsonObject();
            JsonArray share = new JsonArray();
            share.add(seen.shareX);
            share.add(seen.shareY);
            o.add("share", share);
            if (seen.followsBars) {
                JsonArray heights = new JsonArray();
                heights.add(seen.leftHeight);
                heights.add(seen.rightHeight);
                o.add("heights", heights);
            }
            if (seen.wholeScreen) {
                o.addProperty("wholeScreen", true);
            }
            JsonArray places = new JsonArray();
            for (Place place : seen.places) {
                places.add(array(place.box));
            }
            o.add("places", places);
            JsonArray pictures = writePictures(id, seen, used);
            if (!pictures.isEmpty()) {
                o.add("pictures", pictures);
            }
            layers.add(id.toString(), o);
        });
        JsonObject root = new JsonObject();
        root.addProperty("_comment", NOTE);
        root.add("layers", layers);
        try {
            Files.createDirectories(path().getParent());
            Files.writeString(path(), GSON.toJson(root), StandardCharsets.UTF_8);
            cleanPictures(used);
        } catch (IOException e) {
            Constants.LOG.warn("Hudscope: cannot write {}", path(), e);
        }
    }
}
