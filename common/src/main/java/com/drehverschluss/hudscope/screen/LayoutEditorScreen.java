package com.drehverschluss.hudscope.screen;

import com.drehverschluss.hudscope.config.ConfigKey;
import com.drehverschluss.hudscope.config.ConfigValues;
import com.drehverschluss.hudscope.config.EffectPosition;
import com.drehverschluss.hudscope.config.HudArea;
import com.drehverschluss.hudscope.config.HudscopeConfig;
import com.drehverschluss.hudscope.hud.Hud;
import com.drehverschluss.hudscope.hud.HudRenderer;
import com.drehverschluss.hudscope.hud.HudScale;
import com.drehverschluss.hudscope.hud.Layout;
import com.drehverschluss.hudscope.hud.effect.EffectBlock;
import com.drehverschluss.hudscope.layer.LayerBox;
import com.drehverschluss.hudscope.layer.LayerNames;
import com.drehverschluss.hudscope.layer.LayerPart;
import com.drehverschluss.hudscope.layer.LayerRules;
import com.drehverschluss.hudscope.layer.LayerSpots;
import com.drehverschluss.hudscope.layout.HudAnchor;
import com.drehverschluss.hudscope.layout.HudLayers;
import com.drehverschluss.hudscope.layout.HudLayout;
import com.drehverschluss.hudscope.layout.HudPart;
import com.drehverschluss.hudscope.layout.HudSizes;
import com.drehverschluss.hudscope.layout.Movable;
import com.drehverschluss.hudscope.layout.Placement;
import com.drehverschluss.hudscope.layout.SkillBars;
import com.drehverschluss.hudscope.screen.book.SkillBookScreen;
import com.drehverschluss.hudscope.server.ServerLink;
import com.drehverschluss.hudscope.state.EditorSamples;
import com.drehverschluss.hudscope.state.HudState;
import com.drehverschluss.hudscope.state.StateCollector;
import com.mojang.blaze3d.platform.Window;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.components.toasts.SystemToast;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import org.lwjgl.glfw.GLFW;

/**
 * The layout editor (built like the editors of Perilscope and Flaskborne): the real HUD with example data, the world darkened below it, a
 * frame with its name around every movable part ({@link HudPart}), a line from an attached part to the dock point of its parent.
 * <ul>
 *     <li>Dragging an attached part moves it on its parent ({@link HudLayout#attachedAt}); its attached children come along. Dragging a
 *     detached part moves it on the screen, on the anchor of the third its middle is in ({@link HudLayout#detachedAt}). A part cannot leave
 *     the screen. While dragging, the part snaps ({@link #SNAP} px, with a guide line) to the edges and the middle of the screen, to the
 *     edges and middles of the other parts and to its home, its default place on its parent, which attaches it again. Shift: no snapping
 *     and no grid. The grid (2, 4 or 8 px) puts the place on a multiple, where it does not snap.</li>
 *     <li>Dragging an effect block frees it (position "Free (Editor)"); attaching it again puts it beside its orb.</li>
 *     <li>Right click: a menu to detach or attach the part where it is, to bring it forward or send it backward, to reset it and to hide or
 *     show it. Arrow keys move the selected part by 1 px, with Shift by 10 px; Page Up and Page Down bring it forward and send it backward.
 *     Ctrl+Z undoes the last change, again and again. A right click in the place of the selected part opens its menu, also where a smaller
 *     part lies on it.</li>
 *     <li>Sizes ({@link Placement#scale()}, 50 to 200 %): drag a handle at a free corner of the selected part, turn the wheel over it, press
 *     plus or minus, or use the menu. Steps of 5 %, and it snaps to sizes with whole screen pixels per HUD pixel and to the largest one that
 *     fits on the screen; Shift: steps of 1 % without snapping. Going further is allowed, the name then says that it sticks out. Attaching
 *     and detaching keep the size that is seen.</li>
 *     <li>Forward and backward ({@link #layerStep}): past the next part that lies on this one; the frames and what a click finds stay the
 *     same, so a part hidden by another one can still be taken.</li>
 *     <li>The skill bars 2 and 3 ({@link SkillBars}) also turn upright and back ({@link #toggleUpright}, in the menu).</li>
 *     <li>Hidden parts are drawn faded, parts of a missing mod grey with a hint ({@code PartTint}).</li>
 *     <li>The displays of the game and other mods ({@link LayerPart}, {@link LayerEditing}): those ticked in the list ({@link LayerListScreen})
 *     and all changed ones have a frame too and are moved, sized, hidden and reset the same way. One that is not there right now has a
 *     pale box where it was seen last. With the examples on, those of the game show one ({@code layer.LayerSamples}) and the others a pale
 *     picture of how they looked last.</li>
 *     <li>The buttons and the hints cover the upper edge of the screen, so they are gone while the mouse drags or sizes something, and Tab
 *     puts them away until it is pressed again. What lies below them can then be clicked.</li>
 *     <li>While something is selected, the names of all others are gone and their frames pale and empty; the mouse shows the name of another one,
 *     but not during a drag. A click beside everything brings the names back.</li>
 * </ul>
 * What a server sets ({@link ServerLink}) shows its frame but cannot be changed. An operator changes it in a draft that nobody else sees; the
 * button "For All Players" gives it to everyone. Leaving with a changed draft asks what to do with it ({@link #leave}).
 * <p>
 * Every change is in effect at once and is written when the screen closes, however that happens (Done, Esc); "Cancel" puts the layout back
 * first. Mouse positions are turned into HUD pixels, so the editor also works while the HUD is drawn a GUI step smaller ({@link HudScale}).
 */
public final class LayoutEditorScreen extends Screen {
    private static final SystemToast.SystemToastId TOAST = new SystemToast.SystemToastId();
    private static final int TOP = 4;
    private static final int BUTTON_HEIGHT = 20;
    private static final int GAP = 4;
    private static final int SMALL_WIDTH = 70;
    private static final int WIDE_WIDTH = 110;
    private static final int SAMPLES_WIDTH = 130;
    /** How close (HUD pixels) a part has to come to an edge, a middle or its home to snap to it. */
    private static final int SNAP = 4;
    private static final List<Integer> GRIDS = List.of(0, 2, 4, 8);
    private static final int UNDO_STEPS = 100;

    private static final int LABEL_PAD = 2;
    /** Behind a name, nearly opaque like a tooltip, so it can be read over the decorations of a theme. */
    private static final int LABEL_BACKGROUND = 0xF0100010;
    private static final int SELECTED_COLOR = 0xFFFFFFFF;
    private static final int HOVER_TEXT = 0xFFE0E0E0;
    private static final int IDLE_TEXT = 0xFFA0A0A0;
    private static final int NOTE_TEXT = 0xFF8A8A8A;
    private static final int SELECTED_NOTE_TEXT = 0xFFC8C8C8;
    private static final int HINT_COLOR = 0xFFE0E0E0;
    private static final int KEYS_COLOR = 0xFFAAAAAA;
    private static final int WARNING_COLOR = 0xFFFFFF55;
    private static final int DRAFT_COLOR = 0xFFFFAA00;
    private static final int GUIDE_COLOR = 0xD0FFFF55;
    private static final int HOME_COLOR = 0x90FFFF55;
    /** Frames of the parts of a missing mod. */
    private static final int MISSING_COLOR = 0x909090;
    /** Alpha of the frames and lines of the parts that are not selected, and while another one is. */
    private static final int IDLE_ALPHA = 0x70;
    private static final int PALE_ALPHA = 0x38;
    private static final int HOVER_ALPHA = 0xD0;
    /** Which names get their place first: the large parts, the belt last (its name may go inside it). */
    private static final List<HudPart> LABEL_ORDER = List.of(HudPart.LEFT_ORB, HudPart.RIGHT_ORB, HudPart.GOOD_EFFECTS, HudPart.BAD_EFFECTS,
            HudPart.CAST_BAR, HudPart.CLASS_RESOURCES, HudPart.ARTIFACTS, HudPart.TEMPERATURE, HudPart.SHIELD, HudPart.MEDALLION,
            HudPart.ROLL_CHARGES, HudPart.SKILL_BAR_2, HudPart.SKILL_BAR_3, HudPart.BELT);
    /** Not drawn in creative (the editor shows their frames, so they can be placed all the same). */
    private static final List<HudPart> NOT_IN_CREATIVE = List.of(HudPart.LEFT_ORB, HudPart.RIGHT_ORB, HudPart.SHIELD, HudPart.MEDALLION);
    /** Half the size of the marks at the ends of a line: a diamond on the dock point, a square on the part. */
    private static final int MARK = 2;
    /** The handles at the free corners of the selected part: half their size, and how close (HUD pixels) the mouse has to be. */
    private static final int HANDLE = 2;
    private static final int HANDLE_REACH = 4;
    /** Sizes go in steps of 5 %, with Shift of 1 %. */
    private static final double SIZE_STEP = 0.05;
    private static final double SIZE_FINE = 0.01;
    /** So close to a sharp size or to the largest one that fits, dragging takes that one. */
    private static final double SIZE_SNAP = 0.03;
    /** A step this close to such a size is left out, so there are no two nearly the same. */
    private static final double SIZE_NEAR = 0.012;
    private static final double SAME_SIZE = 1e-4;
    /** Frames of the displays of the game and other mods, and what fills the place of one that is not there. */
    private static final int LAYER_COLOR = 0x8FE8D0;
    private static final int ABSENT_COLOR = 0x308FE8D0;
    /** How solid the last look of a display that is not there is drawn, and of a hidden one. */
    private static final double LAST_LOOK = 0.55;
    private static final double LAST_LOOK_HIDDEN = 0.3;
    /** Ticks the buttons and hints stay away after a turn of the wheel. */
    private static final int WHEEL_TICKS = 20;
    /** As long as the server waits for a layout. */
    private static final int ADOPT_TICKS = 200;
    private static final int MENU_ROW = 12;
    private static final int MENU_PAD = 4;
    /** Where a skill bar goes when it is turned upright on the belt: to the right edge of the screen, the third one beside the second one. */
    private static final int UPRIGHT_MARGIN = 4;

    /** The examples and the grid stay as the player chose them until the game is closed. */
    private static boolean samples = true;
    private static int grid;

    private final Screen parent;
    /** What "Cancel" goes back to. */
    private final HudscopeConfig.Snapshot before;
    /** What was before each change, the last one first. */
    private final Deque<HudscopeConfig.Snapshot> undo = new ArrayDeque<>();
    /** What the server set in the last tick, and whether this player is an operator there. */
    private Set<HudArea> locked = Set.of();
    private boolean operator;
    /** How to leave once the server has the draft; null: not leaving. */
    private Runnable afterAdopting;
    /** How long the editor still waits for the server to take the draft; 0: it is not on its way. */
    private int adoptTicks;
    private Movable selected;
    private Movable dragged;
    /** From the top left corner of the dragged place to the mouse, in whole HUD pixels. */
    private int grabX;
    private int grabY;
    /** The drag changed the layout already (one undo step for the whole drag). */
    private boolean dragChanged;
    /** The part the arrow keys moved last (one undo step for a row of presses). */
    private Movable nudged;
    /** The part the wheel or the keys sized last (one undo step for a row of them). */
    private Movable stepped;
    /** The handle being dragged; null: none. */
    private Sizing resize;
    /** Guide lines of the last snap, HUD pixels; -1: none. */
    private int guideX = -1;
    private int guideY = -1;
    /** The home of the dragged part, and whether it snapped there. */
    private HudLayout.Rect home;
    private boolean atHome;
    /** The dragged part was detached at its home and is still there: it must not be attached again before it has left. */
    private boolean leaving;
    private boolean cancelled;
    private boolean resetArmed;
    /** On the way to the list of the other displays and back: nothing is saved yet. */
    private boolean inList;
    /** Tab put the buttons and hints away. */
    private boolean barHidden;
    /** The mouse is dragging or sizing something right now (a click alone does not count). */
    private boolean dragging;
    /** Ticks since the wheel sized something for which the buttons and hints stay away. */
    private int wheelTicks;
    private Menu menu;
    private Button undoButton;
    private Button resetPartButton;
    private Button resetAllButton;
    private Button adoptButton;
    private int hintY;

    public LayoutEditorScreen(Screen parent) {
        super(Component.translatable("hudscope.editor.title"));
        this.parent = parent;
        this.before = HudscopeConfig.snapshot();
    }

    /** The display of the game or another mod has a frame in the editor. */
    public static boolean shows(ResourceLocation id) {
        return LayerEditing.shown(id);
    }

    // ------------------------------------------------------------------------------------------------ screen

    @Override
    protected void init() {
        HudLayout.editor(true);
        HudRenderer.dimWorld(true);
        EditorSamples.set(samples);
        locked = HudscopeConfig.rules().locked();
        operator = ServerLink.operator();
        if (operator) {
            HudscopeConfig.startDraft();
        }
        if (!inList) {
            LayerSpots.measureAgain();
        }
        inList = false;
        List<AbstractWidget> row = new ArrayList<>();
        row.add(Button.builder(CommonComponents.GUI_DONE, button -> onClose())
                .tooltip(HudscopeConfig.drafting() ? Tooltip.create(Component.translatable("hudscope.editor.draft.done.tooltip")) : null).width(SMALL_WIDTH).build());
        row.add(Button.builder(CommonComponents.GUI_CANCEL, button -> cancel())
                .tooltip(Tooltip.create(Component.translatable("hudscope.editor.cancel.tooltip"))).width(SMALL_WIDTH).build());
        undoButton = Button.builder(Component.translatable("hudscope.editor.undo"), button -> undo())
                .tooltip(Tooltip.create(Component.translatable("hudscope.editor.undo.tooltip"))).width(SMALL_WIDTH).build();
        row.add(undoButton);
        resetPartButton = Button.builder(Component.translatable("hudscope.editor.reset_part"), button -> {
            if (selected != null) {
                resetPart(selected);
            }
        }).tooltip(Tooltip.create(Component.translatable("hudscope.editor.reset_part.tooltip"))).width(WIDE_WIDTH).build();
        row.add(resetPartButton);
        resetAllButton = Button.builder(Component.translatable("hudscope.editor.reset_all"), button -> resetAll())
                .tooltip(Tooltip.create(Component.translatable("hudscope.editor.reset_all.tooltip"))).width(WIDE_WIDTH).build();
        row.add(resetAllButton);
        row.add(CycleButton.onOffBuilder(samples).withTooltip(on -> Tooltip.create(Component.translatable("hudscope.editor.samples.tooltip")))
                .create(0, 0, SAMPLES_WIDTH, BUTTON_HEIGHT, Component.translatable("hudscope.editor.samples"), (button, on) -> {
                    samples = on;
                    EditorSamples.set(on);
                }));
        row.add(CycleButton.<Integer>builder(size -> size == 0 ? CommonComponents.OPTION_OFF : Component.translatable("hudscope.editor.grid.px", size))
                .withValues(GRIDS).withInitialValue(grid).withTooltip(size -> Tooltip.create(Component.translatable("hudscope.editor.grid.tooltip")))
                .create(0, 0, WIDE_WIDTH, BUTTON_HEIGHT, Component.translatable("hudscope.editor.grid"), (button, size) -> grid = size));
        boolean displays = !HudscopeConfig.fixed(HudscopeConfig.LAYERS);
        Button layers = Button.builder(Component.translatable("hudscope.editor.layers"), button -> {
            inList = true;
            minecraft.setScreen(new LayerListScreen(this));
        }).tooltip(Tooltip.create(displays ? Component.translatable("hudscope.editor.layers.tooltip") : ServerLink.locked(HudArea.DISPLAYS))).width(WIDE_WIDTH).build();
        layers.active = displays;
        row.add(layers);
        if (SkillBars.available()) {
            row.add(Button.builder(Component.translatable("hudscope.book.title"), button -> leave(() -> minecraft.setScreen(new SkillBookScreen(parent))))
                    .tooltip(Tooltip.create(Component.translatable("hudscope.editor.book.tooltip"))).width(SMALL_WIDTH).build());
        }
        if (operator) {
            adoptButton = Button.builder(Component.translatable("hudscope.editor.adopt"), button -> askAdopt())
                    .tooltip(Tooltip.create(Component.translatable("hudscope.editor.adopt.tooltip"))).width(SAMPLES_WIDTH).build();
            row.add(adoptButton);
        }
        hintY = placeRows(row) + 6;
        refreshButtons();
        refreshBar();
    }

    /** Centred rows at the top, as many buttons in a row as fit; returns the bottom of the last row. */
    private int placeRows(List<AbstractWidget> widgets) {
        int y = TOP;
        int i = 0;
        while (i < widgets.size()) {
            int end = i;
            int total = widgets.get(i).getWidth();
            while (end + 1 < widgets.size() && total + GAP + widgets.get(end + 1).getWidth() <= width - 2 * GAP) {
                end++;
                total += GAP + widgets.get(end).getWidth();
            }
            int x = (width - total) / 2;
            for (int k = i; k <= end; k++) {
                AbstractWidget widget = widgets.get(k);
                widget.setPosition(x, y);
                widget.setHeight(BUTTON_HEIGHT);
                addRenderableWidget(widget);
                x += widget.getWidth() + GAP;
            }
            i = end + 1;
            y += BUTTON_HEIGHT + GAP;
        }
        return y - GAP;
    }

    @Override
    public void tick() {
        if (wheelTicks > 0) {
            wheelTicks--;
        }
        if (!refreshServer()) {
            return;
        }
        refreshButtons();
        refreshBar();
    }

    /**
     * The server sets something else now, or this player became an operator or is none any more. That ends the draft at once.
     *
     * @return false: there is nothing left to do here, the editor is closed
     */
    private boolean refreshServer() {
        Set<HudArea> now = HudscopeConfig.rules().locked();
        boolean operatorNow = ServerLink.operator();
        if (!ServerLink.editorOpen()) {
            ServerLink.say(ServerLink.editorLocked());
            close();
            return false;
        }
        if (adoptTicks > 0) {
            if (!HudscopeConfig.draftChanged()) {
                // everyone has it now
                adoptTicks = 0;
                if (afterAdopting != null) {
                    afterAdopting.run();
                    return false;
                }
            } else if (--adoptTicks == 0) {
                // the server did not take it, the chat says why
                afterAdopting = null;
            }
        }
        if (now.equals(locked) && operatorNow == operator) {
            return true;
        }
        undo.clear();
        menu = null;
        dragged = null;
        resize = null;
        dragging = false;
        rebuildWidgets();
        return true;
    }

    /** The server sets where this is, and the player is not trying it out. */
    private static boolean fixed(Movable part) {
        return HudscopeConfig.fixed(part instanceof HudPart own ? HudscopeConfig.placementKey(own) : HudscopeConfig.LAYERS);
    }

    private void adopt() {
        adoptTicks = ADOPT_TICKS;
        ServerLink.adopt(before);
    }

    private void askAdopt() {
        menu = new Menu(adoptButton, Component.translatable("hudscope.editor.adopt.warning"),
                List.of(new Menu.Entry(Component.translatable("hudscope.editor.adopt.yes"), this::adopt, true), new Menu.Entry(CommonComponents.GUI_CANCEL, () -> {}, true)));
    }

    /** The buttons and hints are there. */
    private boolean barShown() {
        return !barHidden && !dragging && wheelTicks == 0;
    }

    /** Buttons that are away take no clicks and show no tooltip. */
    private void refreshBar() {
        boolean shown = barShown();
        for (GuiEventListener child : children()) {
            if (child instanceof AbstractWidget widget) {
                widget.visible = shown;
            }
        }
        if (!shown) {
            setFocused(null);
        }
    }

    private void toggleBar() {
        barHidden = !barHidden;
        if (menu != null && menu.part == null) {
            // the question belongs to its button
            menu = null;
        }
        refreshBar();
    }

    private void refreshButtons() {
        if (undoButton == null) {
            return;
        }
        undoButton.active = !undo.isEmpty();
        resetPartButton.active = selected != null && !fixed(selected) && !atDefault(selected);
        resetAllButton.active = ownChanged() || layersChanged();
        if (!resetAllButton.active) {
            resetArmed = false;
        }
        resetAllButton.setMessage(Component.translatable(resetArmed ? "hudscope.editor.reset_all.confirm" : "hudscope.editor.reset_all"));
    }

    private static boolean layersChanged() {
        return !HudscopeConfig.fixed(HudscopeConfig.LAYERS) && changed(HudscopeConfig.LAYERS);
    }

    private static boolean ownChanged() {
        return !HudscopeConfig.fixed(HudscopeConfig.LAYOUT_BELT) && HudscopeConfig.layoutKeys().stream().anyMatch(LayoutEditorScreen::changed);
    }

    private void cancel() {
        leave(() -> {
            cancelled = true;
            HudscopeConfig.restore(before);
            close();
        });
    }

    @Override
    public void onClose() {
        leave(this::close);
    }

    private void close() {
        minecraft.setScreen(parent);
    }

    /** Leaves at once, or if a changed draft would be lost, asks first: give it to everyone and leave, throw it away and leave, or stay. */
    private void leave(Runnable how) {
        if (!HudscopeConfig.draftChanged()) {
            how.run();
            return;
        }
        if (adoptTicks > 0) {
            // on its way to the server already
            afterAdopting = how;
            return;
        }
        menu = new Menu(Component.translatable("hudscope.editor.draft.close"),
                List.of(new Menu.Entry(Component.translatable("hudscope.editor.adopt"), () -> {
                    // the server asks this editor for the draft, so it stays open until everyone has it
                    afterAdopting = how;
                    adopt();
                }, true), new Menu.Entry(Component.literal("  ").append(Component.translatable("hudscope.editor.adopt.warning")), () -> {}, false),
                        new Menu.Entry(Component.translatable("hudscope.editor.draft.discard"), how, true),
                        new Menu.Entry(Component.translatable("hudscope.editor.draft.keep"), () -> {}, true)));
    }

    @Override
    public void removed() {
        HudLayout.editor(false);
        HudRenderer.dimWorld(false);
        EditorSamples.set(false);
        LayerSpots.noExamples();
        dragged = null;
        resize = null;
        if (!inList) {
            finish();
        }
    }

    /** Leaves the editor for good, also from the list of the other displays. */
    void finish() {
        inList = false;
        HudscopeConfig.endDraft();
        LayerSpots.save();
        if (!HudscopeConfig.save()) {
            Minecraft mc = Minecraft.getInstance();
            mc.getToasts().addToast(SystemToast.multiline(mc, TOAST, title,
                    Component.translatable("config.hudscope.not_saved", HudscopeConfig.SPEC.displayPath())));
        }
        if (!cancelled && parent instanceof ConfigScreen config) {
            config.keepLayout();
        }
    }

    /** No blur and no darkening here: the HUD darkens the world below itself ({@link HudRenderer#dimWorld}). */
    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {}

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        View v = view();
        if (v != null) {
            boolean covered = menu != null || children().stream().anyMatch(widget -> widget.isMouseOver(mouseX, mouseY));
            Movable hover = dragged != null ? dragged : menu != null && menu.part != null ? menu.part : covered ? null : v.partAt(mouseX, mouseY);
            v.draw(g, hover);
        }
        // no tooltip of a button over the menu
        super.render(g, menu != null ? -1 : mouseX, menu != null ? -1 : mouseY, partialTick);
        if (barShown()) {
            int y = lines(g, Component.translatable(HudscopeConfig.drafting() ? "hudscope.editor.hint.draft" : "hudscope.editor.hint"), hintY, HINT_COLOR);
            y = lines(g, Component.translatable("hudscope.editor.hint.keys"), y, KEYS_COLOR);
            Component server = serverHint();
            if (server != null) {
                y = lines(g, server, y + 2, HudscopeConfig.drafting() ? DRAFT_COLOR : WARNING_COLOR);
            }
            if (v != null && layoutShrinks(v)) {
                y = lines(g, Component.translatable("hudscope.editor.shrinks"), y + 2, WARNING_COLOR);
            }
            if (!Hud.isActive()) {
                lines(g, Component.translatable("hudscope.editor.hud_off"), y + 2, WARNING_COLOR);
            }
        } else if (barHidden) {
            Component back = Component.translatable("hudscope.editor.bar_hidden");
            int y = height - font.lineHeight - LABEL_PAD;
            g.fill(0, y - LABEL_PAD, font.width(back) + 2 * LABEL_PAD, height, LABEL_BACKGROUND);
            g.drawString(font, back, LABEL_PAD, y, KEYS_COLOR);
        }
        if (HudscopeConfig.drafting() && !barShown()) {
            // the long hint is away, but this has to stay in sight
            Component draft = Component.translatable("hudscope.editor.draft.short");
            int x = (width - font.width(draft)) / 2;
            g.fill(x - LABEL_PAD, TOP - LABEL_PAD, x + font.width(draft) + LABEL_PAD, TOP + font.lineHeight, LABEL_BACKGROUND);
            g.drawString(font, draft, x, TOP, DRAFT_COLOR);
        }
        if (menu != null) {
            menu.render(g, mouseX, mouseY);
        }
    }

    /** Whose layout this is, on a server that sets one; null: nothing to say. */
    private static Component serverHint() {
        MutableComponent areas = null;
        for (HudArea area : List.of(HudArea.LAYOUT, HudArea.DISPLAYS)) {
            if (HudscopeConfig.locked(area)) {
                if (!HudscopeConfig.drafting()) {
                    // both are never locked here without a draft
                    return ServerLink.locked(area).append(" ").append(Component.translatable("hudscope.editor.locked.rest." + area.key()));
                }
                Component name = Component.translatable("message.hudscope.server.area." + area.key());
                areas = areas == null ? Component.empty().append(name) : areas.append(", ").append(name);
            }
        }
        return areas == null ? null : Component.translatable("hudscope.editor.draft", areas);
    }

    /** Centred, wrapped to the screen; returns the line below. */
    private int lines(GuiGraphics g, Component text, int y, int color) {
        for (FormattedCharSequence line : font.split(text, width - 2 * GAP)) {
            g.drawCenteredString(font, line, width / 2, y, color);
            y += font.lineHeight + 1;
        }
        return y;
    }

    /** The HUD is drawn smaller than with the default layout because the belt group no longer fits (an attached belt moved sideways). */
    private static boolean layoutShrinks(View v) {
        Window window = Minecraft.getInstance().getWindow();
        return v.scale.hud() < HudScale.of(window.getWidth(), window.getHeight(), window.getGuiScale(), HudScale.MIN_WIDTH).hud();
    }

    // ------------------------------------------------------------------------------------------------ mouse and keys

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (menu != null) {
            Menu open = menu;
            menu = null;
            if (open.click(mouseX, mouseY) && open.part != null) {
                // the size can be changed again and again
                menu = new Menu(open.part, open.x, open.y);
            }
            return true;
        }
        if (super.mouseClicked(mouseX, mouseY, button)) {
            return true;
        }
        resetArmed = false;
        View v = view();
        if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT && v != null && selected != null && !fixed(selected)) {
            double[] corner = v.handleAt(selected, mouseX, mouseY);
            if (corner != null) {
                resize = selected instanceof LayerPart layer ? new LayerResize(v, layer, corner, v.hudX(mouseX), v.hudY(mouseY))
                        : new Resize(v, (HudPart) selected, corner, v.hudX(mouseX), v.hudY(mouseY));
                nudged = null;
                stepped = null;
                return true;
            }
        }
        boolean onSelected = button == GLFW.GLFW_MOUSE_BUTTON_RIGHT && v != null && selected != null && v.contains(selected, mouseX, mouseY);
        Movable part = onSelected ? selected : v != null ? v.partAt(mouseX, mouseY) : null;
        selected = part;
        nudged = null;
        stepped = null;
        if (part == null) {
            return false;
        }
        if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT && fixed(part)) {
            return true;
        }
        if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            HudLayout.Rect r = v.place(part);
            dragged = part;
            dragChanged = false;
            grabX = Mth.floor(v.hudX(mouseX)) - r.x();
            grabY = Mth.floor(v.hudY(mouseY)) - r.y();
            leaving = part instanceof HudPart own && !HudscopeConfig.placement(own).attached() && closeTo(v.home(part), r.x(), r.y());
            return true;
        }
        if (button == GLFW.GLFW_MOUSE_BUTTON_RIGHT) {
            menu = new Menu(part, (int) mouseX, (int) mouseY);
            return true;
        }
        return false;
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if ((resize != null || dragged != null) && button == GLFW.GLFW_MOUSE_BUTTON_LEFT && !dragging) {
            dragging = true;
            refreshBar();
        }
        if (resize != null && button == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            View v = view();
            if (v != null) {
                resize.to(v, v.hudX(mouseX), v.hudY(mouseY), !hasShiftDown());
            }
            return true;
        }
        if (dragged == null || button != GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
        }
        View v = view();
        if (v != null) {
            drag(v, dragged, Mth.floor(v.hudX(mouseX)) - grabX, Mth.floor(v.hudY(mouseY)) - grabY, !hasShiftDown());
        }
        return true;
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            dragged = null;
            resize = null;
            dragging = false;
            refreshBar();
            dragChanged = false;
            guideX = -1;
            guideY = -1;
            home = null;
            atHome = false;
        }
        return super.mouseReleased(mouseX, mouseY, button);
    }

    /** The wheel over the selected part: larger or smaller. */
    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        // some systems turn the wheel sideways while Shift is held
        double scroll = scrollY != 0 ? scrollY : scrollX;
        View v = view();
        if (menu == null && dragged == null && resize == null && scroll != 0 && v != null && selected != null && v.contains(selected, mouseX, mouseY)) {
            stepSize(selected, scroll > 0, hasShiftDown());
            wheelTicks = WHEEL_TICKS;
            refreshBar();
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    /** Plus and minus wherever they are on the keyboard. */
    @Override
    public boolean charTyped(char typed, int modifiers) {
        if ((typed == '+' || typed == '-') && menu == null && selected != null && dragged == null && resize == null) {
            stepSize(selected, typed == '+', false);
            return true;
        }
        return super.charTyped(typed, modifiers);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (menu != null && keyCode == GLFW.GLFW_KEY_ESCAPE) {
            menu = null;
            return true;
        }
        if (menu != null && menu.question) {
            return true;
        }
        boolean shift = (modifiers & GLFW.GLFW_MOD_SHIFT) != 0;
        boolean control = (modifiers & (Minecraft.ON_OSX ? GLFW.GLFW_MOD_SUPER : GLFW.GLFW_MOD_CONTROL)) != 0;
        if (keyCode == GLFW.GLFW_KEY_TAB && !shift && !control) {
            toggleBar();
            return true;
        }
        if (control && keyCode == GLFW.GLFW_KEY_Z) {
            undo();
            return true;
        }
        if (selected != null && dragged == null && resize == null) {
            int step = shift ? 10 : 1;
            int dx = keyCode == GLFW.GLFW_KEY_LEFT ? -step : keyCode == GLFW.GLFW_KEY_RIGHT ? step : 0;
            int dy = keyCode == GLFW.GLFW_KEY_UP ? -step : keyCode == GLFW.GLFW_KEY_DOWN ? step : 0;
            if (dx != 0 || dy != 0) {
                nudge(selected, dx, dy);
                return true;
            }
            if (keyCode == GLFW.GLFW_KEY_PAGE_UP || keyCode == GLFW.GLFW_KEY_PAGE_DOWN) {
                if (selected instanceof HudPart part) {
                    moveLayer(part, keyCode == GLFW.GLFW_KEY_PAGE_UP);
                }
                return true;
            }
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    // ------------------------------------------------------------------------------------------------ changes

    /**
     * Drags the part to {@code x, y} (HUD pixels): to its home if it is that close (attached again there), else snapped to an edge or a
     * middle, else on the grid; then {@link #moved}.
     */
    void drag(View v, Movable moved, int x, int y, boolean snapping) {
        HudPart part = moved instanceof HudPart own ? own : null;
        HudLayout.Rect r = v.place(moved);
        if (r == null) {
            return;
        }
        HudLayout.Rect size = part != null && part.floating() ? EffectBlock.freeSize(v.scale, v.layout.parts().scale(part)) : r;
        home = v.home(moved);
        atHome = false;
        guideX = -1;
        guideY = -1;
        boolean near = closeTo(home, x, y);
        leaving &= near;
        if (snapping && near && !leaving) {
            atHome = true;
            dragChanged |= change(part != null ? attachedHome(v, part) : LayerEditing.atHome((LayerPart) moved), !dragChanged);
            return;
        }
        if (snapping) {
            List<HudLayout.Rect> others = v.others(moved);
            int[] sx = snap(x, size.w(), v.width(), others, true);
            int[] sy = snap(y, size.h(), v.height(), others, false);
            x = sx[0];
            y = sy[0];
            guideX = sx[1];
            guideY = sy[1];
            if (grid > 0 && guideX < 0) {
                x = Math.round(x / (float) grid) * grid;
            }
            if (grid > 0 && guideY < 0) {
                y = Math.round(y / (float) grid) * grid;
            }
        }
        dragChanged |= change(part != null ? moved(v, part, x, y) : LayerEditing.moved((LayerPart) moved, x / v.factor, y / v.factor), !dragChanged);
    }

    /** So close to its home that a part snaps there. */
    private static boolean closeTo(HudLayout.Rect home, int x, int y) {
        return home != null && Math.abs(x - home.x()) <= SNAP && Math.abs(y - home.y()) <= SNAP;
    }

    /**
     * The closest of the edges and middles of the screen and of the other parts on one axis, if it is {@link #SNAP} or closer: the
     * position that lines up with it and where to draw the guide; else the position as it is, without a guide.
     *
     * @return {position, guide or -1}
     */
    private static int[] snap(int position, int size, int screen, List<HudLayout.Rect> others, boolean horizontal) {
        List<int[]> targets = new ArrayList<>();
        targets.add(new int[] {0, 0});
        targets.add(new int[] {(screen - size) / 2, screen / 2});
        targets.add(new int[] {screen - size, screen - 1});
        for (HudLayout.Rect o : others) {
            int start = horizontal ? o.x() : o.y();
            int end = horizontal ? o.right() : o.bottom();
            targets.add(new int[] {start, start});
            targets.add(new int[] {end, end});
            targets.add(new int[] {start - size, start});
            targets.add(new int[] {end - size, end});
            targets.add(new int[] {start + (end - start - size) / 2, (start + end) / 2});
        }
        int[] best = {position, -1};
        int distance = SNAP + 1;
        for (int[] target : targets) {
            int d = Math.abs(target[0] - position);
            if (d < distance) {
                distance = d;
                best = target;
            }
        }
        return best;
    }

    /** Moves the part by {@code dx, dy}; an attached effect block stays attached (its deviation changes). */
    void nudge(Movable moved, int dx, int dy) {
        View v = view();
        if (moved instanceof LayerPart layer) {
            if (v != null && v.place(layer) != null) {
                LayerBox b = LayerEditing.box(layer);
                if (change(LayerEditing.moved(layer, b.left() + dx / v.factor, b.top() + dy / v.factor), !layer.equals(nudged))) {
                    nudged = layer;
                    stepped = null;
                }
            }
            return;
        }
        HudPart part = (HudPart) moved;
        HudLayout.Rect r = v != null ? v.place(part) : null;
        if (r == null) {
            return;
        }
        Placement p = HudscopeConfig.placement(part);
        ConfigValues next;
        if (part.floating() && p.attached()) {
            next = HudscopeConfig.values().with(HudscopeConfig.placementKey(part), p.attached(p.x() + dx, p.y() + dy));
        } else {
            // an attached part goes by whole pixels of its parent, which are larger or smaller while that has a size
            double pixel = p.attached() && part.parent() != null ? v.layout.parts().scale(part.parent()) : 1;
            next = moved(v, part, r.x() + (int) Math.round(dx * pixel), r.y() + (int) Math.round(dy * pixel));
        }
        if (change(next, nudged != part)) {
            nudged = part;
            stepped = null;
        }
    }

    /**
     * The values with the place of the part at {@code x, y} (HUD pixels, kept on the screen): an attached part stays on its parent, a
     * detached one gets the anchor of the third its middle is in. An effect block becomes free.
     */
    ConfigValues moved(View v, HudPart part, int x, int y) {
        HudLayout.Rect r = v.place(part);
        if (part.floating()) {
            HudLayout.Rect size = EffectBlock.freeSize(v.scale, v.layout.parts().scale(part));
            int fx = Mth.clamp(x, 0, Math.max(0, v.width() - size.w()));
            int fy = Mth.clamp(y, 0, Math.max(0, v.height() - size.h()));
            HudAnchor anchor = HudAnchor.nearest(fx + size.w() / 2, fy + size.h() / 2, v.width(), v.height());
            Placement p = alone(v, part).detached(anchor, anchor.offsetX(fx, v.width(), size.w()), anchor.offsetY(fy, v.height(), size.h()));
            return HudscopeConfig.values().with(HudscopeConfig.placementKey(part), p).with(HudscopeConfig.effectsPositionKey(part), EffectPosition.FREE);
        }
        int cx = Mth.clamp(x, 0, Math.max(0, v.width() - r.w()));
        int cy = Mth.clamp(y, 0, Math.max(0, v.height() - r.h()));
        HudLayout parts = v.layout.parts();
        Placement p = HudscopeConfig.placement(part).attached() ? parts.attachedAt(part, cx, cy) : parts.detachedAt(part, cx, cy);
        return HudscopeConfig.values().with(HudscopeConfig.placementKey(part), p);
    }

    /** The placement of a part once it no longer grows with its parent: in the size it shows now, so nothing changes to see. */
    private static Placement alone(View v, HudPart part) {
        Placement p = HudscopeConfig.placement(part);
        HudLayout parts = v.layout.parts();
        return p.attached() && part.parent() != null && parts.scale(part) != p.scale() ? p.sized(round(parts.scale(part)), false) : p;
    }

    /** The placement of a part once it grows with its parent: again in the size it shows now. */
    private static Placement onParent(View v, HudPart part) {
        Placement p = HudscopeConfig.placement(part);
        HudLayout parts = v.layout.parts();
        return p.attached() || part.parent() == null || parts.scale(part.parent()) == 1 ? p : p.sized(round(parts.scale(part) / parts.scale(part.parent())), false);
    }

    /** As the config stores it. */
    private static double round(double size) {
        return Math.round(size * 1e6) / 1e6;
    }

    /** Attached at its home: no deviation; an effect block beside its orb. Hidden stays, and so does the size it shows. */
    private static ConfigValues attachedHome(View v, HudPart part) {
        ConfigValues next = HudscopeConfig.values().with(HudscopeConfig.placementKey(part), onParent(v, part).attach());
        return part.floating() ? next.with(HudscopeConfig.effectsPositionKey(part), EffectPosition.BESIDE_ORB) : next;
    }

    /** Detaches the part where it is, or attaches it where it is; an effect block is attached beside its orb. */
    void toggleAttached(HudPart part) {
        View v = view();
        HudLayout.Rect r = v != null ? v.place(part) : null;
        if (r == null) {
            return;
        }
        Placement now = HudscopeConfig.placement(part);
        ConfigValues next;
        if (part.floating()) {
            next = now.attached() ? moved(v, part, r.x(), r.y()) : attachedHome(v, part);
        } else {
            HudLayout parts = v.layout.parts();
            Placement size = now.attached() ? alone(v, part) : onParent(v, part);
            Placement place = now.attached() ? parts.detachedAt(part, r.x(), r.y()) : parts.attachedAt(part, r.x(), r.y());
            next = HudscopeConfig.values().with(HudscopeConfig.placementKey(part), place.sized(size.scale(), size.overflow()));
        }
        change(next, true);
    }

    // ---- sizes

    /**
     * Gives the part this size of its own. Up to the largest one that fits on the screen everything stays on it; beyond that the layout
     * remembers that the player wants it so. The parts it shares the screen with keep the sizes they show now.
     *
     * @return false: nothing changed
     */
    boolean setSize(HudPart part, double wanted, boolean newStep) {
        View v = view();
        if (v == null) {
            return false;
        }
        HudLayout parts = v.layout.parts();
        double size = round(Mth.clamp(wanted, Placement.MIN_SCALE, Placement.MAX_SCALE));
        boolean fits = v.sizes().fits(part, size);
        ConfigValues next = HudscopeConfig.values();
        for (HudPart other : HudPart.values()) {
            Placement p = HudscopeConfig.placement(other);
            double shown = round(HudSizes.shownOwn(parts, other));
            if (other != part && HudSizes.together(part, other) && !other.floating() && (shown != p.scale() || fits && p.overflow())) {
                next = next.with(HudscopeConfig.placementKey(other), p.sized(shown, !fits && p.overflow()));
            }
        }
        return change(next.with(HudscopeConfig.placementKey(part), HudscopeConfig.placement(part).sized(size, !fits)), newStep);
    }

    /** One step larger or smaller: 5 %, or the sharp size or the largest one that fits if it comes before that; fine: 1 %. */
    void stepSize(Movable sized, boolean larger, boolean fine) {
        View v = view();
        if (v == null) {
            return;
        }
        double now = sized instanceof HudPart own ? HudSizes.shownOwn(v.layout.parts(), own) : LayerEditing.placement((LayerPart) sized).scale();
        double next = now;
        if (fine) {
            next = larger ? Math.floor(now / SIZE_FINE + 1 + SAME_SIZE) * SIZE_FINE : Math.ceil(now / SIZE_FINE - 1 - SAME_SIZE) * SIZE_FINE;
        } else {
            for (double size : steps(sized instanceof HudPart own ? goodSizes(v, own) : LayerEditing.sharp())) {
                if (larger ? size > now + SAME_SIZE && (next == now || size < next) : size < now - SAME_SIZE && (next == now || size > next)) {
                    next = size;
                }
            }
        }
        if (next != now) {
            if (sized instanceof LayerPart layer ? sizeLayer(layer, next, !layer.equals(stepped)) : setSize((HudPart) sized, next, stepped != sized)) {
                stepped = sized;
                nudged = null;
            }
        }
    }

    /** @return false: nothing changed */
    boolean sizeLayer(LayerPart layer, double size, boolean newStep) {
        return change(LayerEditing.sized(layer, round(Mth.clamp(size, Placement.MIN_SCALE, Placement.MAX_SCALE))), newStep);
    }

    /** The sizes that are better than the ones between them: sharp ones and the largest one that fits. */
    private static List<Double> goodSizes(View v, HudPart part) {
        HudSizes sizes = v.sizes();
        List<Double> good = new ArrayList<>(sizes.sharp(part));
        double largest = sizes.largest(part);
        good.removeIf(size -> size != largest && Math.abs(size - largest) < SIZE_NEAR);
        good.add(largest);
        return good;
    }

    /** Those sizes and the usual steps between them. */
    private static List<Double> steps(List<Double> good) {
        List<Double> steps = new ArrayList<>(good);
        for (int i = (int) Math.round(Placement.MIN_SCALE / SIZE_STEP); i <= Math.round(Placement.MAX_SCALE / SIZE_STEP); i++) {
            double size = i * SIZE_STEP;
            // 100 % is always a step
            if (Math.abs(size - 1) < SAME_SIZE || good.stream().noneMatch(g -> Math.abs(g - size) < SIZE_NEAR)) {
                steps.add(size);
            }
        }
        return steps;
    }

    private static double snapSize(List<Double> goodSizes, double size) {
        double best = Math.round(size / SIZE_STEP) * SIZE_STEP;
        double distance = SIZE_SNAP;
        for (double good : goodSizes) {
            if (Math.abs(good - size) < distance) {
                distance = Math.abs(good - size);
                best = good;
            }
        }
        return best;
    }

    /** A corner being dragged. */
    private interface Sizing {
        /** To the mouse, HUD pixels. */
        void to(View v, double mouseX, double mouseY, boolean snapping);
    }

    /** A corner of a display of the game or another mod: it grows from the point it is anchored at. */
    private final class LayerResize implements Sizing {
        private final LayerPart part;
        private final double fixedX;
        private final double fixedY;
        /** From there to the corner in size 1. */
        private final double toX;
        private final double toY;
        private final double grabX;
        private final double grabY;
        private boolean changed;

        LayerResize(View v, LayerPart part, double[] corner, double mouseX, double mouseY) {
            this.part = part;
            double[] pivot = v.pivot(part);
            HudLayout.Rect r = v.place(part);
            double scale = LayerEditing.placement(part).scale();
            fixedX = r.x() + pivot[0] * r.w();
            fixedY = r.y() + pivot[1] * r.h();
            toX = (corner[0] - pivot[0]) * r.w() / scale;
            toY = (corner[1] - pivot[1]) * r.h() / scale;
            grabX = mouseX - (r.x() + corner[0] * r.w());
            grabY = mouseY - (r.y() + corner[1] * r.h());
        }

        @Override
        public void to(View v, double mouseX, double mouseY, boolean snapping) {
            double x = mouseX - grabX - fixedX;
            double y = mouseY - grabY - fixedY;
            double size = Mth.clamp((x * toX + y * toY) / (toX * toX + toY * toY), Placement.MIN_SCALE, Placement.MAX_SCALE);
            size = snapping ? snapSize(LayerEditing.sharp(), size) : Math.round(size / SIZE_FINE) * SIZE_FINE;
            if (Math.abs(size - LayerEditing.placement(part).scale()) > SAME_SIZE) {
                changed |= sizeLayer(part, size, !changed);
            }
        }
    }

    /** A corner of the selected part being dragged. The part grows from the point it hangs on, so the corner follows the mouse. */
    private final class Resize implements Sizing {
        private final HudPart part;
        /** The point that stays, real HUD pixels. */
        private final double fixedX;
        private final double fixedY;
        /** From there to the corner in size 1. */
        private final double toX;
        private final double toY;
        /** From the corner to the mouse. */
        private final double grabX;
        private final double grabY;
        private final double parentScale;
        private boolean changed;

        Resize(View v, HudPart part, double[] corner, double mouseX, double mouseY) {
            this.part = part;
            HudLayout parts = v.layout.parts();
            double[] pivot = v.pivot(part);
            HudLayout.Rect r = v.place(part);
            double scale = parts.scale(part);
            fixedX = r.x() + pivot[0] * r.w();
            fixedY = r.y() + pivot[1] * r.h();
            toX = (corner[0] - pivot[0]) * r.w() / scale;
            toY = (corner[1] - pivot[1]) * r.h() / scale;
            grabX = mouseX - (r.x() + corner[0] * r.w());
            grabY = mouseY - (r.y() + corner[1] * r.h());
            boolean attached = HudscopeConfig.placement(part).attached() && part.parent() != null;
            parentScale = attached ? parts.scale(part.parent()) : 1;
        }

        @Override
        public void to(View v, double mouseX, double mouseY, boolean snapping) {
            double x = mouseX - grabX - fixedX;
            double y = mouseY - grabY - fixedY;
            double size = Mth.clamp((x * toX + y * toY) / (toX * toX + toY * toY) / parentScale, Placement.MIN_SCALE, Placement.MAX_SCALE);
            size = snapping ? snapSize(goodSizes(v, part), size) : Math.round(size / SIZE_FINE) * SIZE_FINE;
            if (Math.abs(size - HudscopeConfig.placement(part).scale()) > SAME_SIZE || Math.abs(size - HudSizes.shownOwn(v.layout.parts(), part)) > SAME_SIZE) {
                changed |= setSize(part, size, !changed);
            }
        }
    }

    /** Automatic, on, off: the next one. */
    void nextVisibility(HudPart part) {
        change(HudscopeConfig.values().with(HudscopeConfig.placementKey(part), HudscopeConfig.placement(part).nextVisibility()), true);
    }

    void toggleHidden(Movable hidden) {
        if (hidden instanceof LayerPart layer) {
            change(LayerEditing.hidden(layer, !LayerRules.hidden(layer.id())), true);
        } else if (hidden instanceof HudPart part && part.hideable()) {
            Placement p = HudscopeConfig.placement(part);
            change(HudscopeConfig.values().with(HudscopeConfig.placementKey(part), p.hidden(!p.hidden())), true);
        }
    }

    /**
     * Turns a skill bar upright or back. On the belt an upright bar would stand in the middle of the view, so from there it goes to the right
     * edge of the screen; anywhere else it turns around its middle and, attached, stays on its parent.
     */
    void toggleUpright(HudPart part) {
        View v = view();
        if (v == null || !part.skillBar()) {
            return;
        }
        Placement p = HudscopeConfig.placement(part);
        Placement next = p.upright(!p.vertical());
        double scale = v.layout.parts().scale(part);
        if (SkillBars.atHome(part)) {
            int columns = SkillBars.number(part) - SkillBars.number(HudPart.SKILL_BAR_2);
            int x = UPRIGHT_MARGIN + columns * (Mth.ceil(Layout.SLOT_WIDTH * scale) + UPRIGHT_MARGIN);
            Placement alone = alone(v, part);
            next = alone.upright(true).detached(HudAnchor.CENTER_RIGHT, -x, 0);
        } else {
            HudLayout.Rect r = v.place(part);
            int w = Mth.ceil(part.width(next) * scale - SAME_SIZE);
            int h = Mth.ceil(part.height(next, v.layout.skillRow()) * scale - SAME_SIZE);
            int x = Mth.clamp(r.x() + (r.w() - w) / 2, 0, Math.max(0, v.width() - w));
            int y = Mth.clamp(r.y() + (r.h() - h) / 2, 0, Math.max(0, v.height() - h));
            if (p.attached()) {
                // a bar counts from the lower middle of its place, so turned it is moved by half of what it is now higher or lower
                double pixel = v.layout.parts().scale(HudPart.BELT);
                next = next.attached(p.x() + (int) Math.round((x + w / 2.0 - r.x() - r.w() / 2.0) / pixel),
                        p.y() + (int) Math.round((y + h - r.bottom()) / pixel));
            } else {
                HudAnchor anchor = HudAnchor.nearest(x + w / 2, y + h / 2, v.width(), v.height());
                next = next.detached(anchor, anchor.offsetX(x, v.width(), w), anchor.offsetY(y, v.height(), h));
            }
        }
        change(HudscopeConfig.values().with(HudscopeConfig.placementKey(part), next), true);
    }

    /** Brings the part forward (or sends it backward) past the next part that lies on it; nothing if there is none. */
    void moveLayer(HudPart part, boolean front) {
        View v = view();
        Placement next = v != null ? layerStep(v, part, front) : null;
        if (next != null) {
            change(HudscopeConfig.values().with(HudscopeConfig.placementKey(part), next), true);
        }
    }

    /**
     * One step forward or backward: past the nearest part in that direction whose place overlaps the one of this part. Parts the game never
     * shows (hidden, or of a missing mod) do not count. Where the part then lies as it would without a layer of its own, it has none.
     *
     * @return null: no part in that direction overlaps it
     */
    private static Placement layerStep(View v, HudPart part, boolean front) {
        List<HudPart> order = HudLayers.order();
        List<HudPart> overlapping = order.stream().filter(other -> other != part && v.overlap(part, other)).toList();
        int step = front ? 1 : -1;
        for (int i = order.indexOf(part) + step; i >= 0 && i < order.size(); i += step) {
            HudPart other = order.get(i);
            if (!overlapping.contains(other)) {
                continue;
            }
            Integer layer = HudLayers.past(part, other, front);
            if (layer == null) {
                return null;
            }
            int usual = HudLayers.layerWithoutPlayer(part);
            boolean same = overlapping.stream().allMatch(o -> HudLayers.inFront(part, layer, o, HudLayers.layer(o))
                    == HudLayers.inFront(part, usual, o, HudLayers.layer(o)));
            return HudscopeConfig.placement(part).onLayer(same ? null : layer);
        }
        return null;
    }

    /**
     * Back to the default layout: attached at its home, shown and on its usual layer; an effect block also gets its default position again. A
     * skill bar stays automatic, on or off as it is.
     */
    void resetPart(Movable changed) {
        if (changed instanceof LayerPart layer) {
            change(LayerEditing.reset(layer), true);
            return;
        }
        HudPart part = (HudPart) changed;
        ConfigValues next = HudscopeConfig.values().with(HudscopeConfig.placementKey(part), standard(part));
        if (part.floating()) {
            next = reset(next, HudscopeConfig.effectsPositionKey(part));
        }
        change(next, true);
    }

    /**
     * The first click asks, the second one puts every part back. If displays of other mods were changed too, a menu below the button asks
     * whether those go back as well.
     */
    void resetAll() {
        if (layersChanged()) {
            menu = new Menu(resetAllButton, Component.translatable("hudscope.editor.reset_all.which"),
                    List.of(new Menu.Entry(Component.translatable("hudscope.editor.reset_all.own"), () -> resetAll(false), ownChanged()),
                            new Menu.Entry(Component.translatable("hudscope.editor.reset_all.layers"), () -> resetAll(true), true),
                            new Menu.Entry(CommonComponents.GUI_CANCEL, () -> {}, true)));
            return;
        }
        if (!resetArmed) {
            resetArmed = true;
            refreshButtons();
            return;
        }
        resetArmed = false;
        resetAll(false);
    }

    private void resetAll(boolean layers) {
        ConfigValues next = HudscopeConfig.values();
        for (ConfigKey<?> key : HudscopeConfig.layoutKeys()) {
            next = reset(next, key);
        }
        change(layers ? reset(next, HudscopeConfig.LAYERS) : next, true);
    }

    /** One step back. */
    void undo() {
        resetArmed = false;
        nudged = null;
        stepped = null;
        HudscopeConfig.Snapshot last = undo.pollFirst();
        if (last != null) {
            HudscopeConfig.restore(last);
        }
        refreshButtons();
    }

    /**
     * Puts the values in effect; a new step remembers the values before it for {@link #undo}. Nothing happens if nothing changes: then the
     * step is still to come, for example while the first pixels of a drag leave a part at its home.
     *
     * @return false: nothing changed
     */
    private boolean change(ConfigValues wanted, boolean newStep) {
        ConfigValues now = HudscopeConfig.values();
        ConfigValues next = HudscopeConfig.allowed(wanted);
        if (next.changesFrom(now).isEmpty()) {
            return false;
        }
        if (newStep) {
            undo.addFirst(HudscopeConfig.snapshot());
            while (undo.size() > UNDO_STEPS) {
                undo.removeLast();
            }
        }
        HudscopeConfig.preview(next);
        refreshButtons();
        return true;
    }

    private static <T> ConfigValues reset(ConfigValues values, ConfigKey<T> key) {
        return values.with(key, key.defaultValue());
    }

    private static <T> boolean changed(ConfigKey<T> key) {
        return !key.defaultValue().equals(HudscopeConfig.values().get(key));
    }

    /** What {@link #resetPart} gives the part. */
    private static Placement standard(HudPart part) {
        return part.skillBar() ? part.standard().visibleLike(HudscopeConfig.placement(part)) : part.standard();
    }

    private static boolean atDefault(Movable shown) {
        if (shown instanceof LayerPart layer) {
            return !LayerRules.changed(layer.id());
        }
        HudPart part = (HudPart) shown;
        return standard(part).equals(HudscopeConfig.placement(part)) && (!part.floating() || !changed(HudscopeConfig.effectsPositionKey(part)));
    }

    // ------------------------------------------------------------------------------------------------ what is shown

    /** The view of this frame; null before the first state of a world. */
    View view() {
        HudState s = StateCollector.latest();
        if (s == null) {
            return null;
        }
        HudScale scale = HudScale.current();
        return new View(scale, Layout.of(scale, s.skills().rowVisible(), s.creativeLayout()));
    }

    /** The places of the parts in one frame, in HUD pixels. */
    final class View {
        final HudScale scale;
        final Layout layout;
        /** The own parts in tree order, then the displays of the game and other mods. */
        private final Map<Movable, HudLayout.Rect> places = new LinkedHashMap<>();
        /** HUD pixels per GUI pixel (1, or more while the HUD is drawn smaller). */
        private final double factor;
        private HudSizes sizes;
        /** Those that are not there but drawn as they looked last. */
        private final Set<LayerPart> remembered = new HashSet<>();

        View(HudScale scale, Layout layout) {
            this.scale = scale;
            this.layout = layout;
            this.factor = scale.gui() / scale.hud();
            for (HudPart part : HudPart.values()) {
                if (part.floating()) {
                    EffectBlock block = EffectBlock.of(part == HudPart.GOOD_EFFECTS, scale, layout);
                    if (block != null) {
                        places.put(part, block.reserved());
                    }
                } else if (HudLayout.exists(part)) {
                    places.put(part, layout.parts().place(part));
                }
            }
            for (LayerPart layer : LayerEditing.parts()) {
                places.put(layer, LayerEditing.rect(LayerEditing.box(layer), factor));
            }
        }

        /** What fits on the screen, from the sizes shown in this frame. */
        HudSizes sizes() {
            if (sizes == null) {
                sizes = layout.sizes(scale);
            }
            return sizes;
        }

        /** The point of a part (share of its place) that stays where it is while it grows. */
        double[] pivot(Movable sized) {
            if (sized instanceof LayerPart layer) {
                HudAnchor anchor = LayerEditing.anchor(layer);
                return new double[] {anchor.shareX(), anchor.shareY()};
            }
            HudPart part = (HudPart) sized;
            if (part.floating()) {
                boolean left = part == HudPart.GOOD_EFFECTS;
                EffectBlock block = EffectBlock.of(left, scale, layout);
                return block != null ? block.pivot(left) : new double[] {0.5, 0.5};
            }
            Placement p = HudscopeConfig.placement(part);
            return p.attached() ? new double[] {part.pivotX(), part.pivotY()} : new double[] {p.anchor().shareX(), p.anchor().shareY()};
        }

        /** The corners a part can be sized with (0 or 1 each: left or right, top or bottom): the ones that move away from its {@link #pivot}. */
        List<double[]> corners(Movable part) {
            List<double[]> corners = new ArrayList<>();
            double[] pivot = pivot(part);
            for (int x = 0; x <= 1; x++) {
                for (int y = 0; y <= 1; y++) {
                    if (x != pivot[0] && y != pivot[1]) {
                        corners.add(new double[] {x, y});
                    }
                }
            }
            return corners;
        }

        /** Middle of a handle in HUD pixels, always on the screen so it can be reached. */
        int[] handle(HudLayout.Rect r, double[] corner) {
            int x = corner[0] == 0 ? r.x() - 1 : r.right();
            int y = corner[1] == 0 ? r.y() - 1 : r.bottom();
            return new int[] {Mth.clamp(x, HANDLE, width() - 1 - HANDLE), Mth.clamp(y, HANDLE, height() - 1 - HANDLE)};
        }

        /** The corner of the handle under the mouse; null: none. */
        double[] handleAt(Movable part, double mouseX, double mouseY) {
            HudLayout.Rect r = places.get(part);
            if (r == null) {
                return null;
            }
            for (double[] corner : corners(part)) {
                int[] at = handle(r, corner);
                if (Math.abs(hudX(mouseX) - at[0] - 0.5) <= HANDLE_REACH && Math.abs(hudY(mouseY) - at[1] - 0.5) <= HANDLE_REACH) {
                    return corner;
                }
            }
            return null;
        }

        int width() {
            return scale.width();
        }

        int height() {
            return scale.height();
        }

        double hudX(double guiX) {
            return guiX * factor;
        }

        double hudY(double guiY) {
            return guiY * factor;
        }

        /** The place of a part in HUD pixels; null: not there. */
        HudLayout.Rect place(Movable part) {
            return places.get(part);
        }

        /** Where the part is attached again: its default place on its parent; an effect block beside its orb. */
        HudLayout.Rect home(Movable moved) {
            if (moved instanceof LayerPart layer) {
                return LayerEditing.seen(layer) ? LayerEditing.rect(LayerEditing.home(layer), factor) : null;
            }
            HudPart part = (HudPart) moved;
            if (part.floating()) {
                return EffectBlock.home(part == HudPart.GOOD_EFFECTS, scale, layout);
            }
            return layout.parts().home(part);
        }

        /** The places of both parts overlap, and the game shows the other one (not hidden, its mod is there). */
        boolean overlap(HudPart part, HudPart other) {
            HudLayout.Rect a = places.get(part);
            HudLayout.Rect b = places.get(other);
            return a != null && b != null && a.overlaps(b) && HudLayout.shown(other) && EditorSamples.missing(other) == null;
        }

        /** The places a dragged part can snap to: all but its own and those of the parts that move with it. */
        List<HudLayout.Rect> others(Movable part) {
            List<HudLayout.Rect> others = new ArrayList<>();
            places.forEach((other, r) -> {
                if (!other.equals(part) && !(other instanceof HudPart a && part instanceof HudPart b && movesWith(a, b))) {
                    others.add(r);
                }
            });
            return others;
        }

        /**
         * The part under the mouse. If places overlap, the smallest one wins; of two the same size the one later in the tree (parts in the
         * belt before the belt, children before their parents).
         */
        Movable partAt(double mouseX, double mouseY) {
            Movable found = null;
            long area = Long.MAX_VALUE;
            for (Movable part : places.keySet()) {
                if (contains(part, mouseX, mouseY)) {
                    HudLayout.Rect r = places.get(part);
                    long a = (long) r.w() * r.h();
                    if (a <= area) {
                        area = a;
                        found = part;
                    }
                }
            }
            return found;
        }

        /** The mouse is in the place of the part. */
        boolean contains(Movable part, double mouseX, double mouseY) {
            double x = hudX(mouseX);
            double y = hudY(mouseY);
            HudLayout.Rect r = places.get(part);
            return r != null && x >= r.x() && x < r.right() && y >= r.y() && y < r.bottom();
        }

        /** Guides, lines, frames and names; the selected part last, so it is on top. */
        void draw(GuiGraphics g, Movable hover) {
            if (samples) {
                g.flush();
                for (Movable part : places.keySet()) {
                    if (part instanceof LayerPart layer && LayerEditing.absent(layer)
                            && LayerEditing.drawLast(g, layer, LayerRules.hidden(layer.id()) ? LAST_LOOK_HIDDEN : LAST_LOOK)) {
                        remembered.add(layer);
                    }
                }
            }
            List<Movable> order = new ArrayList<>(places.keySet());
            if (selected != null && order.remove(selected)) {
                order.add(selected);
            }
            g.pose().pushPose();
            try {
                scale.apply(g);
                g.drawManaged(() -> {
                    guides(g);
                    for (Movable part : order) {
                        if (part instanceof HudPart own) {
                            line(g, own, alpha(part, hover));
                        }
                    }
                    for (Movable part : order) {
                        frame(g, part, alpha(part, hover));
                    }
                    handles(g);
                });
                labels(g, hover);
            } finally {
                g.pose().popPose();
            }
        }

        /** While dragging: the home of the part (bright when it snapped there) and the guide lines of the last snap. */
        private void guides(GuiGraphics g) {
            if (dragged == null) {
                return;
            }
            if (home != null && !atHome) {
                g.renderOutline(home.x(), home.y(), home.w(), home.h(), HOME_COLOR);
            } else if (home != null) {
                g.renderOutline(home.x() - 1, home.y() - 1, home.w() + 2, home.h() + 2, GUIDE_COLOR);
            }
            if (guideX >= 0) {
                g.fill(guideX, 0, guideX + 1, height(), GUIDE_COLOR);
            }
            if (guideY >= 0) {
                g.fill(0, guideY, width(), guideY + 1, GUIDE_COLOR);
            }
        }

        /**
         * The names in HUD pixels, as large as the HUD: one after another, where they cover no name placed before. While something is
         * selected only its name, so there is a free view of where it goes, and the one under the mouse, but not during a drag.
         */
        private void labels(GuiGraphics g, Movable hover) {
            List<Movable> labels = new ArrayList<>();
            if (selected != null) {
                labels.add(selected);
            }
            if (hover != null && !hover.equals(selected) && dragged == null && resize == null) {
                labels.add(hover);
            }
            if (selected == null) {
                for (Movable part : LABEL_ORDER) {
                    if (!labels.contains(part)) {
                        labels.add(part);
                    }
                }
                for (Movable part : places.keySet()) {
                    if (!labels.contains(part)) {
                        labels.add(part);
                    }
                }
            }
            List<int[]> taken = new ArrayList<>();
            for (Movable part : labels) {
                label(g, part, hover, taken);
            }
        }

        private int alpha(Movable part, Movable hover) {
            return part.equals(selected) ? 0xFF : part.equals(hover) && dragged == null && resize == null ? HOVER_ALPHA : selected != null ? PALE_ALPHA : IDLE_ALPHA;
        }

        private void frame(GuiGraphics g, Movable part, int alpha) {
            HudLayout.Rect r = places.get(part);
            if (r == null) {
                return;
            }
            if (selected == null && part instanceof LayerPart layer && LayerEditing.absent(layer) && !remembered.contains(layer)) {
                g.fill(r.x(), r.y(), r.right(), r.bottom(), ABSENT_COLOR);
            }
            g.renderOutline(r.x(), r.y(), r.w(), r.h(), alpha << 24 | color(part));
            if (part.equals(selected)) {
                g.renderOutline(r.x() - 1, r.y() - 1, r.w() + 2, r.h() + 2, SELECTED_COLOR);
            }
        }

        private void handles(GuiGraphics g) {
            HudLayout.Rect r = selected != null && dragged == null && !fixed(selected) ? places.get(selected) : null;
            if (r == null) {
                return;
            }
            for (double[] corner : corners(selected)) {
                int[] at = handle(r, corner);
                g.fill(at[0] - HANDLE - 1, at[1] - HANDLE - 1, at[0] + HANDLE + 2, at[1] + HANDLE + 2, LABEL_BACKGROUND);
                g.fill(at[0] - HANDLE, at[1] - HANDLE, at[0] + HANDLE + 1, at[1] + HANDLE + 1, SELECTED_COLOR);
            }
        }

        /**
         * From the dock point of the parent (a diamond) to the same point of the part (a square); for a detached part from its screen anchor.
         */
        private void line(GuiGraphics g, HudPart part, int alpha) {
            HudLayout.Rect r = places.get(part);
            if (r == null) {
                return;
            }
            Placement p = HudLayout.placement(part);
            HudAnchor anchor;
            int fromX;
            int fromY;
            if (!p.attached() || part.parent() == null) {
                anchor = p.attached() ? part.dock() : p.anchor();
                fromX = anchor.resolveX(width(), 0, 0);
                fromY = anchor.resolveY(height(), 0, 0);
            } else {
                HudLayout.Rect parent = places.get(part.parent());
                if (parent == null) {
                    return;
                }
                anchor = part.dock();
                fromX = parent.x() + anchor.resolveX(parent.w(), 0, 0);
                fromY = parent.y() + anchor.resolveY(parent.h(), 0, 0);
            }
            int toX = r.x() + anchor.resolveX(r.w(), 0, 0);
            int toY = r.y() + anchor.resolveY(r.h(), 0, 0);
            int color = alpha << 24 | color(part);
            segment(g, fromX, fromY, toX, toY, color);
            for (int d = -MARK; d <= MARK; d++) {
                int half = MARK - Math.abs(d);
                g.fill(fromX - half, fromY + d, fromX + half + 1, fromY + d + 1, color);
            }
            g.renderOutline(toX - MARK, toY - MARK, 2 * MARK + 1, 2 * MARK + 1, color);
        }

        /** A line of single pixels (Bresenham) between two points that are moved onto the screen first. */
        private void segment(GuiGraphics g, int x0, int y0, int x1, int y1, int color) {
            int x = Mth.clamp(x0, 0, width() - 1);
            int y = Mth.clamp(y0, 0, height() - 1);
            int toX = Mth.clamp(x1, 0, width() - 1);
            int toY = Mth.clamp(y1, 0, height() - 1);
            int dx = Math.abs(toX - x);
            int dy = -Math.abs(toY - y);
            int sx = x < toX ? 1 : -1;
            int sy = y < toY ? 1 : -1;
            int err = dx + dy;
            while (true) {
                g.fill(x, y, x + 1, y + 1, color);
                if (x == toX && y == toY) {
                    return;
                }
                int e2 = 2 * err;
                if (e2 >= dy) {
                    err += dy;
                    x += sx;
                }
                if (e2 <= dx) {
                    err += dx;
                    y += sy;
                }
            }
        }

        /**
         * The name of a part (HUD pixels) on a nearly opaque dark field with an edge in the colour of the part, a note after it (missing
         * mod, hidden, not in creative, the layer the player set): above the frame at its left or right end, else below it, else inside it at the top; on the screen,
         * where it covers no name placed before. Where there is no such place the name is left out, unless the part is selected or under
         * the mouse. The selected name is white, the one under the mouse light grey, the others grey.
         */
        private void label(GuiGraphics g, Movable part, Movable hover, List<int[]> taken) {
            HudLayout.Rect r = places.get(part);
            if (r == null) {
                return;
            }
            boolean always = part.equals(selected) || part.equals(hover);
            Component name = name(part);
            Component note = note(part);
            int nameWidth = font.width(name);
            int w = nameWidth + (note != null ? font.width(" · ") + font.width(note) : 0) + 2 * LABEL_PAD;
            int h = font.lineHeight + LABEL_PAD;
            int[][] candidates = {{r.x(), r.y() - h}, {r.right() - w, r.y() - h}, {r.x(), r.bottom()}, {r.right() - w, r.bottom()},
                {r.x() + 1, r.y() + 1}};
            int[] chosen = null;
            for (int[] c : candidates) {
                int x = Mth.clamp(c[0], 0, Math.max(0, width() - w));
                int y = c[1];
                if (y < 0 || y + h > height()) {
                    continue;
                }
                int[] box = {x, y, x + w, y + h};
                if (taken.stream().noneMatch(t -> t[0] < box[2] && box[0] < t[2] && t[1] < box[3] && box[1] < t[3])) {
                    chosen = box;
                    break;
                }
            }
            if (chosen == null) {
                if (!always) {
                    return;
                }
                int x = Mth.clamp(r.x(), 0, Math.max(0, width() - w));
                int y = Mth.clamp(r.y() - h, 0, Math.max(0, height() - h));
                chosen = new int[] {x, y, x + w, y + h};
            }
            taken.add(chosen);
            g.fill(chosen[0], chosen[1], chosen[2], chosen[3], LABEL_BACKGROUND);
            g.renderOutline(chosen[0], chosen[1], chosen[2] - chosen[0], chosen[3] - chosen[1], alpha(part, hover) << 24 | color(part));
            int text = part.equals(selected) ? SELECTED_COLOR : part.equals(hover) ? HOVER_TEXT : IDLE_TEXT;
            int x = chosen[0] + LABEL_PAD;
            int y = chosen[1] + LABEL_PAD;
            g.drawString(font, name, x, y, text, false);
            if (note != null) {
                g.drawString(font, Component.literal(" · ").append(note), x + nameWidth, y, part.equals(selected) ? SELECTED_NOTE_TEXT : NOTE_TEXT, false);
            }
        }

        /** What the name says about the part besides: its state, its size, and its layer if the player set one; null: nothing. */
        private Component note(Movable noted) {
            List<Component> notes = new ArrayList<>();
            notes.add(fixed(noted) ? Component.translatable("hudscope.editor.locked") : null);
            if (noted instanceof LayerPart layer) {
                notes.add(LayerRules.hidden(layer.id()) ? Component.translatable("hudscope.editor.hidden") : null);
                notes.add(LayerEditing.seen(layer) ? null : Component.translatable("hudscope.editor.not_seen"));
                double size = LayerEditing.placement(layer).scale();
                notes.add(layer.equals(selected) || size != 1 ? percent(size) : null);
            } else {
                HudPart part = (HudPart) noted;
                notes.add(state(part));
                notes.add(size(part));
                Integer layer = HudscopeConfig.placement(part).layer();
                notes.add(layer != null ? Component.translatable("hudscope.editor.layer", HudLayers.show(layer)) : null);
            }
            MutableComponent text = null;
            for (Component note : notes) {
                if (note != null) {
                    text = text == null ? Component.empty().append(note) : text.append(" · ").append(note);
                }
            }
            return text;
        }

        /** The size of the part in percent, of the selected one always, with what there is to say about it; null: 100 % of another one. */
        private Component size(HudPart part) {
            Placement p = HudscopeConfig.placement(part);
            double shown = HudSizes.shownOwn(layout.parts(), part);
            if (part != selected && p.scale() == 1) {
                return null;
            }
            Component percent = percent(p.scale());
            if (p.overflow() && !sizes().fits(part, shown)) {
                return Component.translatable("hudscope.editor.size.overflow", percent);
            }
            if (Math.abs(shown - p.scale()) > SAME_SIZE) {
                return Component.translatable("hudscope.editor.size.shown", percent, percent(shown));
            }
            return part == selected && p.scale() > 1 && !part.floating() && shown < Placement.MAX_SCALE && Math.abs(shown - sizes().largest(part)) < SAME_SIZE
                    ? Component.translatable("hudscope.editor.size.largest", percent) : percent;
        }

        /** A missing mod, hidden, not drawn in creative; null: none of these. */
        private Component state(HudPart part) {
            Component missing = EditorSamples.missing(part);
            if (missing != null) {
                return missing;
            }
            if (HudscopeConfig.placement(part).auto()) {
                return Component.translatable(HudLayout.ghost(part) ? "hudscope.editor.auto.empty" : "hudscope.editor.auto");
            }
            if (HudLayout.ghost(part)) {
                return Component.translatable("hudscope.editor.hidden");
            }
            return layout.creative() && NOT_IN_CREATIVE.contains(part) ? Component.translatable("hudscope.editor.not_in_creative") : null;
        }
    }

    private static Component percent(double size) {
        return Component.translatable("hudscope.editor.percent", Math.round(size * 100));
    }

    /** The part moves with the dragged one: it hangs on it through attached parts only. */
    private static boolean movesWith(HudPart part, HudPart dragged) {
        for (HudPart p = part; p != null; p = p.parent()) {
            if (p == dragged) {
                return true;
            }
            if (!HudLayout.placement(p).attached()) {
                return false;
            }
        }
        return false;
    }

    private static Component name(Movable part) {
        return part instanceof LayerPart layer ? LayerNames.full(layer.id()) : Component.translatable("hudscope.editor.part." + ((HudPart) part).key());
    }

    /** A colour per part, so frame, line and name belong together at a glance; grey for the parts of a missing mod, one for all of other mods. */
    private static int color(Movable shown) {
        if (!(shown instanceof HudPart part)) {
            return LAYER_COLOR;
        }
        if (EditorSamples.missing(part) != null) {
            return MISSING_COLOR;
        }
        return switch (part) {
            case BELT -> 0xF2D25C;
            case LEFT_ORB -> 0xFF6060;
            case RIGHT_ORB -> 0x60A0FF;
            case SHIELD -> 0xD0D0D0;
            case MEDALLION -> 0x70E070;
            case ROLL_CHARGES -> 0x5488E3;
            case SKILL_BAR_2 -> 0xF0A8E0;
            case SKILL_BAR_3 -> 0xB8D878;
            case CAST_BAR -> 0xC080FF;
            case ARTIFACTS -> 0xFFA040;
            case CLASS_RESOURCES -> 0xFF80C0;
            case TEMPERATURE -> 0x60E0E0;
            case GOOD_EFFECTS -> 0x7ED957;
            case BAD_EFFECTS -> 0xFF6A5A;
        };
    }

    // ------------------------------------------------------------------------------------------------ right click menu

    /**
     * The menu of a part at the mouse (GUI pixels): its name, its size with minus and plus, then detach or attach, for a skill bar upright or
     * across, forward, backward, reset, hide or show (a skill bar: automatic, on or off).
     */
    private final class Menu {
        private record Entry(Component text, Runnable action, boolean active) {}

        /** Width of the minus and of the plus at the right end of the size. */
        private static final int SIGN = 14;

        /** null: a question that belongs to a button. */
        final Movable part;
        /** In the middle of the screen, over everything else. */
        final boolean question;
        private final List<Entry> entries = new ArrayList<>();
        private final Component name;
        private final int x;
        private final int y;
        private final int w;

        /** A question in the middle of the screen; nothing else can be done until it is answered. */
        Menu(Component question, List<Entry> answers) {
            this.part = null;
            this.question = true;
            this.name = question;
            entries.addAll(answers);
            this.w = widest() + 2 * MENU_PAD;
            this.x = Math.max(0, (width - w) / 2);
            this.y = Math.max(0, (height - (entries.size() + 1) * MENU_ROW - 2) / 2);
        }

        /** A question below a button. */
        Menu(Button below, Component question, List<Entry> answers) {
            this.part = null;
            this.question = false;
            this.name = question;
            entries.addAll(answers);
            this.w = widest() + 2 * MENU_PAD;
            this.x = Mth.clamp(below.getX(), 0, Math.max(0, width - w));
            this.y = below.getY() + BUTTON_HEIGHT + 2;
        }

        Menu(Movable part, int mouseX, int mouseY) {
            this.part = part;
            this.question = false;
            this.name = name(part);
            if (fixed(part)) {
                entries.add(new Entry(ServerLink.locked(part instanceof HudPart ? HudArea.LAYOUT : HudArea.DISPLAYS), () -> {}, false));
            } else if (part instanceof LayerPart layer) {
                entries.add(new Entry(Component.translatable("hudscope.editor.menu.size", percent(LayerEditing.placement(layer).scale())), null, true));
                entries.add(new Entry(Component.translatable("hudscope.editor.menu.reset"), () -> resetPart(layer), !atDefault(layer)));
                entries.add(new Entry(Component.translatable(LayerRules.hidden(layer.id()) ? "hudscope.editor.menu.show" : "hudscope.editor.menu.hide"),
                        () -> toggleHidden(layer), true));
            } else {
                own((HudPart) part);
            }
            this.w = widest() + 2 * MENU_PAD;
            int h = (entries.size() + 1) * MENU_ROW + 2;
            this.x = Mth.clamp(mouseX, 0, Math.max(0, width - w));
            this.y = Mth.clamp(mouseY, 0, Math.max(0, height - h));
        }

        private void own(HudPart part) {
            Placement p = HudscopeConfig.placement(part);
            entries.add(new Entry(Component.translatable("hudscope.editor.menu.size", percent(p.scale())), null, true));
            entries.add(new Entry(Component.translatable(p.attached() ? "hudscope.editor.menu.detach" : "hudscope.editor.menu.attach"),
                    () -> toggleAttached(part), true));
            if (part.skillBar()) {
                entries.add(new Entry(Component.translatable(p.vertical() ? "hudscope.editor.menu.across" : "hudscope.editor.menu.upright"),
                        () -> toggleUpright(part), true));
            }
            View v = view();
            entries.add(new Entry(Component.translatable("hudscope.editor.menu.forward"), () -> moveLayer(part, true), v != null && layerStep(v, part, true) != null));
            entries.add(new Entry(Component.translatable("hudscope.editor.menu.backward"), () -> moveLayer(part, false),
                    v != null && layerStep(v, part, false) != null));
            entries.add(new Entry(Component.translatable("hudscope.editor.menu.reset"), () -> resetPart(part), !atDefault(part)));
            if (part.skillBar() && HudscopeConfig.locked(HudArea.LAYOUT)) {
                entries.add(new Entry(Component.translatable("hudscope.editor.menu.bar.player"), () -> {}, false));
            } else if (part.skillBar()) {
                entries.add(new Entry(Component.translatable("hudscope.editor.menu.bar", SkillBars.visibility(p)), () -> nextVisibility(part), true));
            } else if (part.hideable()) {
                entries.add(new Entry(Component.translatable(p.hidden() ? "hudscope.editor.menu.show" : "hudscope.editor.menu.hide"),
                        () -> toggleHidden(part), true));
            }
        }

        private int widest() {
            int widest = font.width(name);
            for (Entry entry : entries) {
                widest = Math.max(widest, font.width(entry.text) + (entry.action == null ? 2 * SIGN + MENU_PAD : 0));
            }
            return widest;
        }

        /** The entry under the mouse; -1: none. */
        private int entryAt(double mouseX, double mouseY) {
            if (mouseX < x || mouseX >= x + w) {
                return -1;
            }
            int row = Mth.floor((mouseY - y - 1) / MENU_ROW) - 1;
            return row >= 0 && row < entries.size() ? row : -1;
        }

        /** Returns whether the menu stays open. */
        boolean click(double mouseX, double mouseY) {
            int i = entryAt(mouseX, mouseY);
            if (i < 0 || !entries.get(i).active) {
                return false;
            }
            if (entries.get(i).action != null) {
                entries.get(i).action.run();
                // the three states of a skill bar follow each other
                return part instanceof HudPart own && own.skillBar() && i == entries.size() - 1;
            }
            int sign = signAt(mouseX);
            if (sign != 0) {
                stepSize(part, sign > 0, hasShiftDown());
            }
            return true;
        }

        /** 1 on the plus, -1 on the minus of the size, else 0. */
        private int signAt(double mouseX) {
            double fromRight = x + w - 1 - mouseX;
            return fromRight < 0 || fromRight >= 2 * SIGN ? 0 : fromRight < SIGN ? 1 : -1;
        }

        private int menuColor() {
            return part != null ? color(part) : SELECTED_COLOR & 0xFFFFFF;
        }

        void render(GuiGraphics g, int mouseX, int mouseY) {
            int h = (entries.size() + 1) * MENU_ROW + 2;
            g.pose().pushPose();
            g.pose().translate(0, 0, 400);
            if (question) {
                g.fill(0, 0, width, height, 0xA0000000);
            }
            g.fill(x, y, x + w, y + h, LABEL_BACKGROUND);
            g.renderOutline(x, y, w, h, 0xFF000000 | menuColor());
            g.drawString(font, name, x + MENU_PAD, y + 3, 0xFF000000 | menuColor(), false);
            g.fill(x + 1, y + MENU_ROW, x + w - 1, y + MENU_ROW + 1, 0x80000000 | menuColor());
            int hover = entryAt(mouseX, mouseY);
            for (int i = 0; i < entries.size(); i++) {
                Entry entry = entries.get(i);
                int top = y + 1 + (i + 1) * MENU_ROW;
                if (entry.action == null) {
                    int sign = i == hover ? signAt(mouseX) : 0;
                    for (int s = -1; s <= 1; s += 2) {
                        int left = x + w - 1 - (s > 0 ? SIGN : 2 * SIGN);
                        g.fill(left + 1, top + 1, left + SIGN - 1, top + MENU_ROW - 1, sign == s ? 0x80FFFFFF : 0x30FFFFFF);
                        g.drawCenteredString(font, s > 0 ? "+" : "\u2212", left + SIGN / 2, top + 2, SELECTED_COLOR);
                    }
                } else if (i == hover && entry.active) {
                    g.fill(x + 1, top, x + w - 1, top + MENU_ROW, 0x50FFFFFF);
                }
                g.drawString(font, entry.text, x + MENU_PAD, top + 2, entry.active ? SELECTED_COLOR : NOTE_TEXT, false);
            }
            g.pose().popPose();
        }
    }

    // ------------------------------------------------------------------------------------------------ for tests

    /** The selected part, null: none. */
    public Movable selected() {
        return selected;
    }

    /** From the list of the other displays: this one was ticked last. */
    void select(Movable part) {
        selected = part;
    }

    /** The part under this point (GUI pixels) as a click would find it; null: none. */
    public Movable partAt(double mouseX, double mouseY) {
        View v = view();
        return v != null ? v.partAt(mouseX, mouseY) : null;
    }

    /** Steps {@link #undo} can go back. */
    public int undoSteps() {
        return undo.size();
    }

    /** The guide lines of the last snap in HUD pixels ({x, y}, -1: none), and whether the dragged part snapped to its home. */
    public int[] guides() {
        return new int[] {guideX, guideY, atHome ? 1 : 0};
    }

    /** A drag as the mouse does it; {@code snapping} false is a drag with Shift held (tests cannot hold Shift). */
    public void dragTo(double mouseX, double mouseY, boolean snapping) {
        View v = view();
        if (v != null && dragged != null) {
            drag(v, dragged, Mth.floor(v.hudX(mouseX)) - grabX, Mth.floor(v.hudY(mouseY)) - grabY, snapping);
        }
    }

    /** Runs the entry of the right click menu with this key ({@code hudscope.editor.menu.<key>}); false: the menu has none such. */
    public boolean menu(String key) {
        if (menu == null) {
            return false;
        }
        for (Menu.Entry entry : menu.entries) {
            if (entry.text.getContents() instanceof TranslatableContents t
                    && (t.getKey().equals("hudscope.editor.menu." + key) || t.getKey().equals("hudscope.editor." + key)) && entry.active && entry.action != null) {
                menu = null;
                entry.action.run();
                return true;
            }
        }
        return false;
    }

    /** The open menu has this entry and it can be clicked (not grey). */
    public boolean menuActive(String key) {
        return menu != null && menu.entries.stream().anyMatch(entry -> entry.active && entry.text.getContents() instanceof TranslatableContents t
                && t.getKey().equals("hudscope.editor.menu." + key));
    }

    /** The grid in px, 0: off. */
    public static void grid(int size) {
        grid = size;
    }
}
