package com.drehverschluss.hudscope.layer;

import com.drehverschluss.hudscope.Constants;
import com.drehverschluss.hudscope.layout.HudLayout;
import com.drehverschluss.hudscope.mixin.BossHealthOverlayAccessor;
import com.drehverschluss.hudscope.mixin.GuiAccessor;
import com.drehverschluss.hudscope.mixin.OptionInstanceAccessor;
import com.drehverschluss.hudscope.mixin.SubtitleAccessor;
import com.drehverschluss.hudscope.mixin.SubtitleOverlayAccessor;
import com.drehverschluss.hudscope.screen.LayoutEditorScreen;
import com.drehverschluss.hudscope.state.EditorSamples;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.components.BossHealthOverlay;
import net.minecraft.client.gui.components.LerpingBossEvent;
import net.minecraft.client.gui.components.SubtitleOverlay;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.sounds.WeighedSoundEvents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.scores.DisplaySlot;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.ScoreAccess;
import net.minecraft.world.scores.ScoreHolder;
import net.minecraft.world.scores.Scoreboard;
import net.minecraft.world.scores.criteria.ObjectiveCriteria;

/**
 * Examples for the displays of the game in the layout editor: right before the game draws one that has nothing to show, the example is put
 * where the game looks, and taken back right after. So the game itself draws it, with everything other mods add (the frames of Enhanced Boss
 * Bars), and between two layers nothing of it is left. Whatever is really there has priority, asked anew in every frame.
 */
public final class LayerSamples {
    private static final UUID BOSS = UUID.fromString("6d0a1c6e-3a0b-4d53-9a53-40e1c0de0040");
    private static final int LONG = 1000;

    /** Puts an example in place; null: the display shows something already. The answer takes it back. */
    private static final Map<ResourceLocation, Supplier<Runnable>> EXAMPLES = new HashMap<>();
    /** Takes back the example that is in place. */
    private static Runnable takeBack;
    private static Objective scores;

    static {
        EXAMPLES.put(ResourceLocation.withDefaultNamespace("boss_overlay"), LayerSamples::boss);
        EXAMPLES.put(ResourceLocation.withDefaultNamespace("title"), LayerSamples::title);
        EXAMPLES.put(ResourceLocation.withDefaultNamespace("scoreboard_sidebar"), LayerSamples::scoreboard);
        EXAMPLES.put(ResourceLocation.withDefaultNamespace("overlay_message"), LayerSamples::message);
        EXAMPLES.put(ResourceLocation.withDefaultNamespace("selected_item_name"), LayerSamples::itemName);
        EXAMPLES.put(ResourceLocation.withDefaultNamespace("subtitle_overlay"), LayerSamples::sounds);
    }

    private LayerSamples() {}

    /** Before the layer is drawn and before any other mod does something there. */
    public static void before(ResourceLocation id) {
        takeBack();
        Supplier<Runnable> example = EXAMPLES.get(id);
        if (example == null) {
            return;
        }
        if (HudLayout.editor() && EditorSamples.on() && LayoutEditorScreen.shows(id)) {
            try {
                takeBack = example.get();
            } catch (RuntimeException e) {
                EXAMPLES.remove(id);
                Constants.LOG.warn("Hudscope: no example for the HUD layer {}", id, e);
            }
        }
        LayerSpots.example(id, takeBack != null);
    }

    /** After the layer, also if somebody cancelled it. */
    public static void takeBack() {
        if (takeBack != null) {
            Runnable back = takeBack;
            takeBack = null;
            back.run();
        }
    }

    /** The layer being drawn shows an example. */
    public static boolean running() {
        return takeBack != null;
    }

    private static GuiAccessor gui() {
        return (Object) Minecraft.getInstance().gui instanceof GuiAccessor gui ? gui : null;
    }

    private static Component text(String key) {
        return Component.translatable("hudscope.editor.sample." + key);
    }

    /** The wither: Enhanced Boss Bars and others know it. */
    private static Runnable boss() {
        BossHealthOverlay overlay = Minecraft.getInstance().gui.getBossOverlay();
        if (!((Object) overlay instanceof BossHealthOverlayAccessor bars) || !bars.hudscope$events().isEmpty()) {
            return null;
        }
        bars.hudscope$events().put(BOSS, new LerpingBossEvent(BOSS, Component.translatable("entity.minecraft.wither"), 0.6f,
                BossEvent.BossBarColor.PURPLE, BossEvent.BossBarOverlay.PROGRESS, false, false, false));
        return () -> bars.hudscope$events().remove(BOSS);
    }

    /** In singleplayer the editor pauses the game: a title that has just begun to fade in stays invisible until it closes, so it does not count. */
    private static Runnable title() {
        GuiAccessor gui = gui();
        if (gui == null || gui.hudscope$title() != null && gui.hudscope$titleTime() > 0
                && !(Minecraft.getInstance().isPaused() && gui.hudscope$titleTime() > gui.hudscope$titleStay() + gui.hudscope$titleFadeOut())) {
            return null;
        }
        Component title = gui.hudscope$title();
        Component subtitle = gui.hudscope$subtitle();
        int time = gui.hudscope$titleTime();
        int stay = gui.hudscope$titleStay();
        int out = gui.hudscope$titleFadeOut();
        gui.hudscope$title(text("title"));
        gui.hudscope$subtitle(text("subtitle"));
        gui.hudscope$titleFadeOut(0);
        gui.hudscope$titleStay(LONG);
        gui.hudscope$titleTime(LONG);
        return () -> {
            gui.hudscope$title(title);
            gui.hudscope$subtitle(subtitle);
            gui.hudscope$titleTime(time);
            gui.hudscope$titleStay(stay);
            gui.hudscope$titleFadeOut(out);
        };
    }

    private static Runnable message() {
        GuiAccessor gui = gui();
        if (gui == null || gui.hudscope$message() != null && gui.hudscope$messageTime() > 0) {
            return null;
        }
        Component message = gui.hudscope$message();
        int time = gui.hudscope$messageTime();
        boolean colors = gui.hudscope$messageColors();
        gui.hudscope$message(text("message"));
        gui.hudscope$messageTime(LONG);
        gui.hudscope$messageColors(false);
        return () -> {
            gui.hudscope$message(message);
            gui.hudscope$messageTime(time);
            gui.hudscope$messageColors(colors);
        };
    }

    /** The item in the hand, else a sword. */
    private static Runnable itemName() {
        GuiAccessor gui = gui();
        if (gui == null || gui.hudscope$itemNameTime() > 0 && !gui.hudscope$namedItem().isEmpty()) {
            return null;
        }
        ItemStack item = gui.hudscope$namedItem();
        int time = gui.hudscope$itemNameTime();
        ItemStack held = Minecraft.getInstance().player.getInventory().getSelected();
        gui.hudscope$namedItem(held.isEmpty() ? new ItemStack(Items.DIAMOND_SWORD) : held);
        gui.hudscope$itemNameTime(LONG);
        return () -> {
            gui.hudscope$namedItem(item);
            gui.hudscope$itemNameTime(time);
        };
    }

    /** The scores are on a scoreboard of their own, that of the world only gets told to show them. */
    private static Runnable scoreboard() {
        Minecraft mc = Minecraft.getInstance();
        Scoreboard board = mc.level.getScoreboard();
        PlayerTeam team = board.getPlayersTeam(mc.player.getScoreboardName());
        DisplaySlot own = team != null ? DisplaySlot.teamColorToSlot(team.getColor()) : null;
        if (board.getDisplayObjective(DisplaySlot.SIDEBAR) != null || own != null && board.getDisplayObjective(own) != null) {
            return null;
        }
        if (scores == null) {
            Scoreboard example = new Scoreboard();
            Objective objective = example.addObjective("hudscope_example", ObjectiveCriteria.DUMMY, text("scoreboard"), ObjectiveCriteria.RenderType.INTEGER, false, null);
            score(example, objective, Items.OAK_LOG, 120);
            score(example, objective, Items.COBBLESTONE, 77);
            score(example, objective, Items.IRON_INGOT, 8);
            scores = objective;
        }
        board.setDisplayObjective(DisplaySlot.SIDEBAR, scores);
        return () -> board.setDisplayObjective(DisplaySlot.SIDEBAR, null);
    }

    private static void score(Scoreboard board, Objective objective, Item item, int value) {
        ScoreAccess score = board.getOrCreatePlayerScore(ScoreHolder.forNameOnly(item.getDescriptionId()), objective);
        score.set(value);
        score.display(item.getDescription());
    }

    /** Also with the subtitles off in the options: the option is on while the example is drawn, nobody is told. */
    private static Runnable sounds() {
        Minecraft mc = Minecraft.getInstance();
        GuiAccessor gui = gui();
        Object option = mc.options.showSubtitles();
        if (gui == null || !((Object) gui.hudscope$sounds() instanceof SubtitleOverlayAccessor sounds) || !(option instanceof OptionInstanceAccessor show)) {
            return null;
        }
        boolean shown = mc.options.showSubtitles().get();
        Vec3 ear = mc.getSoundManager().getListenerTransform().position();
        @SuppressWarnings("unchecked")
        List<Object> list = (List<Object>) sounds.hudscope$subtitles();
        if (shown && list.stream().anyMatch(subtitle -> audible(subtitle, ear, 3000 * mc.options.notificationDisplayTime().get()))) {
            return null;
        }
        boolean listening = sounds.hudscope$listening();
        List<Object> before = new ArrayList<>(list);
        list.clear();
        SubtitleOverlay overlay = gui.hudscope$sounds();
        for (String key : new String[] {"subtitles.entity.cow.ambient", "subtitles.block.door.toggle"}) {
            overlay.onPlaySound(new SimpleSoundInstance(SoundEvents.COW_AMBIENT, SoundSource.NEUTRAL, 1, 1, RandomSource.create(), ear.x, ear.y, ear.z),
                    new WeighedSoundEvents(SoundEvents.COW_AMBIENT.getLocation(), key), Float.POSITIVE_INFINITY);
        }
        show.hudscope$value(true);
        sounds.hudscope$listening(true);
        return () -> {
            show.hudscope$value(shown);
            sounds.hudscope$listening(listening);
            list.clear();
            list.addAll(before);
        };
    }

    private static boolean audible(Object subtitle, Vec3 ear, double displayTime) {
        if (!(subtitle instanceof SubtitleAccessor sound)) {
            return true;
        }
        sound.hudscope$purge(displayTime);
        return !sound.hudscope$playedAt().isEmpty() && sound.hudscope$audible(ear);
    }
}
