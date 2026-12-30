package com.drehverschluss.hudscope.screen.book;

import com.drehverschluss.hudscope.HudscopeClient;
import com.drehverschluss.hudscope.compat.HudSources;
import com.drehverschluss.hudscope.compat.SkillBar;
import com.drehverschluss.hudscope.compat.SkillSource;
import com.drehverschluss.hudscope.compat.SpellInfo;
import com.drehverschluss.hudscope.compat.controls.ControlSource;
import com.drehverschluss.hudscope.config.ConfigValues;
import com.drehverschluss.hudscope.config.HudscopeConfig;
import com.drehverschluss.hudscope.config.KeyMode;
import com.drehverschluss.hudscope.config.SkillsConfig;
import com.drehverschluss.hudscope.hud.KeyLabels;
import com.drehverschluss.hudscope.hud.PixelFont;
import com.drehverschluss.hudscope.input.KeyOverlaps;
import com.drehverschluss.hudscope.input.SkillKeys;
import com.drehverschluss.hudscope.layout.HudPart;
import com.drehverschluss.hudscope.layout.Placement;
import com.drehverschluss.hudscope.layout.SkillBars;
import com.drehverschluss.hudscope.platform.ClientServices;
import com.drehverschluss.hudscope.screen.ConfigScreen;
import com.drehverschluss.hudscope.screen.LayoutEditorScreen;
import com.drehverschluss.hudscope.server.ServerLink;
import com.drehverschluss.hudscope.skill.Place;
import com.drehverschluss.hudscope.skill.SkillAssignment;
import com.drehverschluss.hudscope.skill.SkillPlaces;
import com.drehverschluss.hudscope.skill.SpellBinding;
import com.drehverschluss.hudscope.skill.SpellKey;
import com.drehverschluss.hudscope.state.HudState.Skills.Origin;
import com.drehverschluss.hudscope.state.HudState.Skills.Slot;
import com.mojang.blaze3d.platform.InputConstants;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import net.minecraft.ChatFormatting;
import net.minecraft.Util;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.components.toasts.SystemToast;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.item.ItemStack;
import org.lwjgl.glfw.GLFW;

/**
 * The skill book: on the left the spells the player has right now, one spell mod at a time (bookmarks), and what the mod says about the
 * selected one; on the right the three skill bars.
 * <ul>
 *     <li>Dragging puts a spell into a slot, what was there changes places with it. Shift+click takes the first free slot. Clicking an empty
 *     slot puts the spell there that was clicked in the list.</li>
 *     <li>Right click takes a spell out of its slot: it is hidden then, else it would fill the slot again by itself. Right click in the list
 *     hides a spell or shows it again.</li>
 *     <li>Pressing a key over a slot gives it to the slot, over a spell in the list to the spell itself, over the field for the next bar to
 *     that ({@link BookKeys}). Modifiers and the other mouse buttons work, Delete takes the key away. What the key does besides is said at
 *     once, and the slot stays red ({@link KeyOverlaps}).</li>
 *     <li>The functions of the controls screen are listed by category and go into slots like spells, but never by themselves. One in a slot
 *     can have any item as its sign.</li>
 *     <li>All of it is in effect at once and written to {@code skills.json} (which bars are shown and how they share their keys to
 *     {@code client.json}, the keys of the slots to {@code options.txt}) when the screen closes, however that happens; "Cancel" puts everything
 *     back first.</li>
 * </ul>
 * The spells and the bars are looked at again every tick, so they follow the equipment. The values of a spell are only asked for when it is
 * selected or under the mouse, and again when the equipment changed ({@link #equipment}).
 */
public final class SkillBookScreen extends Screen {
    private static final SystemToast.SystemToastId TOAST = new SystemToast.SystemToastId();
    /** So far the mouse moves before a click becomes a drag. */
    private static final double DRAG = 3;
    private static final int TOOLTIP_WIDTH = 220;
    private static final float TAB_MILLIS = 150f;
    private static final int TAB_ICON = 12;

    /** The mod chosen last, until the game is closed. */
    private static String lastMod = "";

    /** A bookmark: a spell mod, or the functions of the controls screen. It has a picture or an item, or neither. */
    private record Tab(String mod, Component title, ResourceLocation picture, ItemStack item) {
        boolean controls() {
            return mod.equals(SpellKey.CONTROLS);
        }
    }

    /** What the mouse holds, or may hold once it moves. */
    private record Grab(SpellKey spell, Slot slot, double x, double y) {}

    private final Screen parent;
    private final ConfigValues skillsBefore = SkillsConfig.values();
    private final HudscopeConfig.Snapshot configBefore = HudscopeConfig.snapshot();
    private final BookKeys keys = new BookKeys();
    private boolean cancelled;

    private BookLayout l;
    private final List<AbstractWidget> widgets = new ArrayList<>();
    private BookSearch search;
    private String query = "";

    private List<Tab> tabs = List.of();
    private Tab tab;
    /** How far each bookmark is open, 0-1. */
    private final Map<String, Float> open = new HashMap<>();
    private long lastFrame;

    // everything the player has right now, see refresh()
    private List<Slot> slots = List.of();
    private List<SpellKey> spells = List.of();
    private int[] assigned = SkillAssignment.assign(List.of(), Map.of());
    private final BookList list = new BookList();
    /** The function whose sign is being chosen: the list shows items; null: none. */
    private SpellKey picking;
    private int valuesScroll;
    private int valuesLimit;

    private SpellKey selected;
    /** The player clicked it in the list: a click on an empty slot puts it there. */
    private boolean chosen;
    private Grab grab;
    private boolean dragging;
    private BookMessage message;
    private BookButton holdButton;
    private BookButton onceButton;
    private BookButton signButton;
    private BookButton nextBarButton;
    private BookButton layoutButton;
    /** Where the mouse was in the last frame, book pixels. */
    private int mouseX;
    private int mouseY;

    private final Map<SpellKey, SpellInfo> infos = new HashMap<>();
    private int equipment;

    public SkillBookScreen(Screen parent) {
        super(Component.translatable("hudscope.book.title"));
        this.parent = parent;
    }

    private static SkillBar bar() {
        return HudSources.skills();
    }

    private static Component text(String key, Object... args) {
        return Component.translatable("hudscope.book." + key, args);
    }

    // ------------------------------------------------------------------------------------------------ screen

    @Override
    protected void init() {
        l = BookLayout.of(width, height, minecraft.getWindow().getGuiScale());
        widgets.clear();
        grab = null;
        dragging = false;
        search = new BookSearch(font, l.left() + l.leftWidth() - l.searchWidth(), l.searchY(), l.searchWidth(), l.searchHeight(), text("search"), !searchLabel());
        search.setValue(query);
        search.setResponder(value -> {
            query = value;
            list.toTop();
            refresh();
        });
        add(search);
        for (int bar = 0; bar < SkillAssignment.BARS; bar++) {
            int number = bar;
            BookButton button = new BookButton(l.right() + l.rightWidth() - l.barButtonWidth(), l.barY(bar), l.barButtonWidth(), l.barButtonHeight(),
                    () -> bar().placeOf(number) == 0 ? text("bar.belt") : SkillBars.visibility(placement(number)), text("bar.tooltip"),
                    () -> seen(number), () -> toggleBar(number));
            add(button);
        }
        button(0, 0, "automatic", this::automatic);
        layoutButton = new BookButton(l.buttonX(1), l.buttonY(0), l.buttonWidth(), l.buttonHeight(), () -> text("button.layout"),
                text("button.layout.tooltip"), () -> false, () -> minecraft.setScreen(new LayoutEditorScreen(parent)));
        add(layoutButton);
        refreshLayoutButton();
        button(0, 1, "cancel", this::cancel);
        button(1, 1, "done", this::onClose);
        keyButtons();
        int half = (l.leftWidth() - 4) / 2;
        holdButton = new BookButton(l.left(), l.choiceY(), half, l.choiceHeight(), () -> text("hold"), text("hold.tooltip"),
                () -> selected != null && !SkillsConfig.pressOnce(selected), () -> pressOnce(selected, false));
        onceButton = new BookButton(l.left() + l.leftWidth() - half, l.choiceY(), half, l.choiceHeight(), () -> text(l.large() ? "once" : "once.brief"), text("once.tooltip"),
                () -> selected != null && SkillsConfig.pressOnce(selected), () -> pressOnce(selected, true));
        signButton = new BookButton(l.left(), l.choiceY(), l.leftWidth(), l.choiceHeight(), () -> text(picking != null ? "sign.back" : "sign"),
                text("sign.tooltip"), () -> false, this::togglePicking);
        add(holdButton);
        add(onceButton);
        add(signButton);
        refresh();
    }

    /** Whether the bars share their keys, and the next bar. */
    private void keyButtons() {
        int labelWidth = l.large() ? font.width(text("keys")) + 6 : 0;
        int width = (l.rightWidth() - labelWidth - 4) / 2;
        String each = font.width(text("keys.each")) <= width - 6 ? "keys.each" : "keys.each.brief";
        add(new BookButton(l.right() + labelWidth, l.keyModeY(), width, l.keyRowHeight(), () -> text(each), text("keys.each.tooltip"),
                () -> !HudscopeConfig.sharedKeys(), () -> keyMode(KeyMode.PER_BAR)));
        add(new BookButton(l.right() + l.rightWidth() - width, l.keyModeY(), width, l.keyRowHeight(), () -> text("keys.shared"), text("keys.shared.tooltip"),
                HudscopeConfig::sharedKeys, () -> keyMode(KeyMode.SHARED)));
        nextBarButton = new BookButton(l.right() + l.rightWidth() - l.nextBarButtonWidth(), l.nextBarY(), l.nextBarButtonWidth(), l.keyRowHeight(),
                () -> text("next"), text("next.tooltip"), () -> false, this::nextBar);
        add(nextBarButton);
    }

    private void add(AbstractWidget widget) {
        widgets.add(addWidget(widget));
    }

    private void button(int column, int row, String key, Runnable action) {
        add(new BookButton(l.buttonX(column), l.buttonY(row), l.buttonWidth(), l.buttonHeight(), () -> text("button." + key),
                text("button." + key + ".tooltip"), () -> false, action));
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void tick() {
        if (!HudscopeConfig.skillBook()) {
            onClose();
            return;
        }
        refreshLayoutButton();
        refresh();
    }

    /** Grey while the server sets everything the editor changes. */
    private void refreshLayoutButton() {
        boolean open = ServerLink.editorOpen();
        if (open != layoutButton.active) {
            layoutButton.active = open;
            layoutButton.setTooltip(Tooltip.create(open ? text("button.layout.tooltip") : ServerLink.editorLocked()));
        }
    }

    private void cancel() {
        cancelled = true;
        SkillsConfig.preview(skillsBefore);
        HudscopeConfig.restore(configBefore);
        keys.restore();
        onClose();
    }

    @Override
    public void onClose() {
        minecraft.setScreen(parent);
    }

    @Override
    public void removed() {
        save(SkillsConfig.save(), SkillsConfig.SPEC.displayPath());
        save(HudscopeConfig.save(), HudscopeConfig.SPEC.displayPath());
        keys.save();
        if (!cancelled && parent instanceof ConfigScreen config) {
            config.keepLayout();
        }
    }

    private void save(boolean saved, String path) {
        if (!saved) {
            Minecraft mc = Minecraft.getInstance();
            mc.getToasts().addToast(SystemToast.multiline(mc, TOAST, title, Component.translatable("config.hudscope.not_saved", path)));
        }
    }

    // ------------------------------------------------------------------------------------------------ what there is

    /** Reads the spells and bars again; the places come from the file, so a change shows at once. */
    private void refresh() {
        SkillBar bar = bar();
        slots = bar.spells();
        spells = slots.stream().map(slot -> new SpellKey(slot.mod(), slot.spell())).toList();
        assigned = SkillAssignment.assign(spells, SkillsConfig.places(), SpellKey::isControl);
        tabs = tabs(bar);
        if (tab != null || !tabs.isEmpty()) {
            String mod = tab != null ? tab.mod : lastMod;
            tab = tabs.stream().filter(t -> t.mod.equals(mod)).findFirst().orElse(tabs.getFirst());
        }
        if (picking != null && !SkillsConfig.places().containsKey(picking)) {
            picking = null;
        }
        list();
        int now = equipment();
        if (now != equipment) {
            equipment = now;
            infos.clear();
        }
        if (selected == null || !spells.contains(selected) && ControlSource.mapping(selected) == null) {
            select(list.cells().stream().map(BookList.Cell::spell).filter(Objects::nonNull).findFirst().orElse(null), false);
        }
        keys.refresh(new LinkedHashSet<>(spells));
        boolean once = selected != null && bar.canPressOnce(selected);
        holdButton.visible = once;
        onceButton.visible = once;
        signButton.visible = selected != null && selected.isControl();
        signButton.active = selected != null && SkillsConfig.places().containsKey(selected);
        nextBarButton.visible = HudscopeConfig.sharedKeys();
    }

    private static List<Tab> tabs(SkillBar bar) {
        List<Tab> tabs = new ArrayList<>();
        for (SkillSource source : bar.sources()) {
            ResourceLocation symbol = source.symbol();
            boolean picture = symbol != null && symbol.getPath().endsWith(".png");
            ItemStack item = picture || symbol == null ? ItemStack.EMPTY : BuiltInRegistries.ITEM.getOptional(symbol).map(ItemStack::new).orElse(ItemStack.EMPTY);
            tabs.add(new Tab(source.mod(), Component.literal(source.title()), picture ? symbol : null, item));
        }
        tabs.add(new Tab(SpellKey.CONTROLS, text("controls"), null, ItemStack.EMPTY));
        return tabs;
    }

    /** What the left page lists: the spells of the chosen mod, the functions, or the items for a sign. */
    private void list() {
        if (picking != null) {
            list.items(l, query);
        } else if (tab != null && tab.controls()) {
            list.functions(l, query);
        } else if (tab != null) {
            list.spells(l, tab.mod, slots, query);
        }
    }

    /** Another number whenever something changed that the values of the spells may depend on. */
    private int equipment() {
        LocalPlayer player = minecraft.player;
        if (player == null) {
            return 0;
        }
        int hash = spells.hashCode();
        for (SkillSource source : bar().sources()) {
            hash = 31 * hash + source.revision();
        }
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            hash = 31 * hash + ItemStack.hashItemAndComponents(player.getItemBySlot(slot));
        }
        // in no fixed order
        int attributes = 0;
        for (AttributeInstance attribute : player.getAttributes().getSyncableAttributes()) {
            attributes += attribute.getAttribute().value().getDescriptionId().hashCode() * 31 ^ Double.hashCode(attribute.getValue());
        }
        return 31 * hash + attributes;
    }

    private SpellInfo info(SpellKey spell) {
        return infos.computeIfAbsent(spell, key -> bar().info(key));
    }

    /** The settings of the skill bar at whose place this bar (from 0) is; only for one that is not in the belt. */
    private static Placement placement(int bar) {
        return HudscopeConfig.placement(SkillBars.BARS.get(bar().placeOf(bar) - 1));
    }

    /** A spell in this bar (from 0) is to be seen: the bar is in the belt, or the place it has is not switched off. */
    private static boolean shown(int bar) {
        return bar().placeOf(bar) == 0 || !placement(bar).hidden();
    }

    /** The bar itself is to be seen right now: an automatic one only while something is in it. */
    private boolean seen(int bar) {
        return shown(bar) && (bar().placeOf(bar) == 0 || !placement(bar).auto() || filled(bar));
    }

    private boolean filled(int bar) {
        for (int slot = 0; slot < SkillAssignment.SLOTS; slot++) {
            if (assigned[bar * SkillAssignment.SLOTS + slot] != SkillAssignment.FREE) {
                return true;
            }
        }
        return false;
    }

    private static boolean[] shownBars() {
        boolean[] shown = new boolean[SkillAssignment.BARS];
        for (int bar = 0; bar < shown.length; bar++) {
            shown[bar] = shown(bar);
        }
        return shown;
    }

    private static boolean hidden(SpellKey spell) {
        Place place = SkillsConfig.places().get(spell);
        return place != null && place.hidden();
    }

    private int slotOf(SpellKey spell) {
        return SkillPlaces.slotOf(spells, assigned, spell);
    }

    /** In a slot the player sees. */
    private boolean visible(SpellKey spell) {
        int slot = slotOf(spell);
        return slot >= 0 && shown(slot / SkillAssignment.SLOTS);
    }

    /** Spells that are not to be seen although the player did not hide them. */
    private int unplaced() {
        Set<SpellKey> all = new LinkedHashSet<>(spells);
        return (int) all.stream().filter(spell -> !spell.isControl() && !hidden(spell) && !visible(spell)).count();
    }

    // ------------------------------------------------------------------------------------------------ changes

    private void select(SpellKey spell, boolean byPlayer) {
        if (spell == null || !spell.equals(selected)) {
            valuesScroll = 0;
        }
        selected = spell;
        chosen = byPlayer;
    }

    private void places(Map<SpellKey, Place> next) {
        SkillsConfig.preview(SkillsConfig.values().with(SkillsConfig.PLACES, next));
        refresh();
    }

    /** Puts a spell into a slot, both bars counted. */
    void put(SpellKey spell, int slot) {
        places(SkillPlaces.put(spells, SkillsConfig.places(), SpellKey::isControl, spell, slot, shownBars()));
        select(spell, false);
        message = placed(spell, slot);
    }

    private BookMessage placed(SpellKey spell, int slot) {
        int bar = slot / SkillAssignment.SLOTS;
        return BookMessage.of(shown(bar) ? "message.put" : "message.put.hidden", bar().name(spell), bar + 1, slot % SkillAssignment.SLOTS + 1);
    }

    /** Shift+click: the first free slot the player sees; a spell without any slot also takes one in a hidden bar. */
    void toFirstFree(SpellKey spell) {
        int slot = slotOf(spell);
        if (slot >= 0 && visible(spell)) {
            message = BookMessage.of("message.already", bar().name(spell), slot / SkillAssignment.SLOTS + 1, slot % SkillAssignment.SLOTS + 1);
            return;
        }
        int free = slot >= 0 ? SkillPlaces.firstFree(assigned, shownBars(), true) : SkillPlaces.firstFree(assigned, shownBars());
        if (free < 0) {
            message = BookMessage.of("message.full");
        } else {
            put(spell, free);
        }
    }

    /** Takes a spell out of its slot. */
    void remove(SpellKey spell) {
        places(SkillPlaces.remove(spells, SkillsConfig.places(), SpellKey::isControl, spell));
        message = BookMessage.of(spell.isControl() ? "message.removed" : "message.hidden", bar().name(spell));
    }

    /** Right click in the list: hides a spell, or shows it again; takes a function out of its slot. */
    void toggleHidden(SpellKey spell) {
        if (spell.isControl() && slotOf(spell) < 0) {
            return;
        }
        if (!hidden(spell)) {
            remove(spell);
            return;
        }
        places(SkillPlaces.show(spells, SkillsConfig.places(), SpellKey::isControl, spell, shownBars()));
        int slot = slotOf(spell);
        message = slot < 0 ? BookMessage.of("message.full") : placed(spell, slot);
    }

    private void automatic() {
        places(SkillPlaces.automatic(spells, SkillsConfig.places(), SpellKey::isControl));
        message = BookMessage.of("message.automatic");
    }

    /** Automatic, on or off for the skill bar at whose place this bar is. */
    private void toggleBar(int bar) {
        int place = bar().placeOf(bar);
        if (place == 0) {
            message = BookMessage.of("message.belt");
            return;
        }
        HudPart part = SkillBars.BARS.get(place - 1);
        Placement p = HudscopeConfig.placement(part).nextVisibility();
        HudscopeConfig.preview(HudscopeConfig.values().with(HudscopeConfig.placementKey(part), p));
        message = BookMessage.of(p.auto() ? "message.bar.auto" : p.hidden() ? "message.bar.off" : "message.bar.on", bar + 1);
    }

    private void keyMode(KeyMode mode) {
        HudscopeConfig.preview(HudscopeConfig.values().with(HudscopeConfig.KEY_MODE, mode));
        message = BookMessage.of(mode == KeyMode.SHARED ? "message.shared" : "message.each");
        refresh();
    }

    private void nextBar() {
        message = bar().nextBar() ? null : BookMessage.of("message.no_next");
        refresh();
    }

    private void pressOnce(SpellKey spell, boolean once) {
        Set<SpellKey> all = new LinkedHashSet<>(SkillsConfig.values().get(SkillsConfig.PRESS_ONCE));
        if (once) {
            all.add(spell);
        } else {
            all.remove(spell);
        }
        SkillsConfig.preview(SkillsConfig.values().with(SkillsConfig.PRESS_ONCE, Collections.unmodifiableSet(all)));
        message = BookMessage.of(once ? "message.once" : "message.hold", bar().name(spell));
    }

    /** The list shows all items to choose the sign of the selected function from, or the functions again. */
    private void togglePicking() {
        picking = picking == null ? selected : null;
        // the search was for the other list
        search.setValue("");
        list.toTop();
        refresh();
    }

    private void pick(ItemStack item) {
        SpellKey function = picking;
        togglePicking();
        places(SkillPlaces.withItem(SkillsConfig.places(), function, item.isEmpty() ? "" : BuiltInRegistries.ITEM.getKey(item.getItem()).toString()));
        message = null;
    }

    // ---- keys

    /** The mouse is on the field with the key for the next bar. */
    private boolean onNextBarKey(double x, double y) {
        return HudscopeConfig.sharedKeys() && x >= l.nextBarKeyX() && x < l.nextBarKeyX() + l.nextBarKeyWidth() && y >= l.nextBarY()
                && y < l.nextBarY() + l.keyRowHeight();
    }

    /**
     * Gives a key to what is under the mouse.
     *
     * @param key null: takes its key away
     * @return false: there is nothing that can have a key
     */
    private boolean assign(InputConstants.Key key) {
        BookList.Cell cell = cellAt(mouseX, mouseY);
        int slot = cell == null ? slotAt(mouseX, mouseY) : -1;
        KeyMapping mapping;
        BookMessage done;
        if (cell != null && cell.spell() != null) {
            SpellKey spell = cell.spell();
            if (spell.isControl()) {
                message = BookMessage.of("message.key.function");
                return true;
            }
            BookKeys.bind(spell, key);
            mapping = SkillKeys.spellKey(spell);
            done = key == null ? null : BookMessage.of("message.key.spell", keyText(mapping), bar().name(spell));
        } else if (slot >= 0) {
            mapping = BookKeys.ofSlot(slot);
            BookKeys.bind(mapping, key);
            done = key == null ? null : HudscopeConfig.sharedKeys() ? BookMessage.of("message.key.shared", keyText(mapping), slot % SkillAssignment.SLOTS + 1)
                    : BookMessage.of("message.key.slot", keyText(mapping), slot / SkillAssignment.SLOTS + 1, slot % SkillAssignment.SLOTS + 1);
        } else if (onNextBarKey(mouseX, mouseY)) {
            mapping = SkillKeys.NEXT_BAR;
            BookKeys.bind(mapping, key);
            done = key == null ? null : BookMessage.of("message.key.next", keyText(mapping));
        } else {
            return false;
        }
        refresh();
        KeyOverlaps overlaps = mapping != null ? keys.overlaps(mapping) : KeyOverlaps.NONE;
        if (key == null) {
            message = BookMessage.of("message.key.deleted");
        } else if (!overlaps.same().isEmpty()) {
            message = BookMessage.warning("message.twice", keyText(mapping), KeyOverlaps.join(overlaps.same()));
        } else if (!overlaps.hotbar().isEmpty()) {
            message = BookMessage.of("message.hotbar", keyText(mapping), KeyOverlaps.join(overlaps.hotbar()));
        } else {
            message = overlaps.held().isEmpty() ? done : BookMessage.of("message.held", keyText(mapping), KeyOverlaps.join(overlaps.held()));
        }
        return true;
    }

    private static Component keyText(KeyMapping mapping) {
        return mapping.getTranslatedKeyMessage();
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
            if (picking != null) {
                togglePicking();
                return true;
            }
            return super.keyPressed(keyCode, scanCode, modifiers);
        }
        if (getFocused() != search && !dragging) {
            InputConstants.Key key = InputConstants.getKey(keyCode, scanCode);
            // a key without a name in GLFW cannot be written to the files
            boolean usable = key.getType() == InputConstants.Type.KEYSYM && !BookKeys.isModifier(keyCode);
            if (usable && assign(keyCode == GLFW.GLFW_KEY_DELETE ? null : key)) {
                return true;
            }
            // like the inventory: the key that opens the book closes it as well
            if (HudscopeClient.BOOK_KEY.matches(keyCode, scanCode)) {
                onClose();
                return true;
            }
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    // ------------------------------------------------------------------------------------------------ mouse and keys

    private BookList.Cell cellAt(double x, double y) {
        if (y < l.listY() || y >= l.listY() + l.listHeight()) {
            return null;
        }
        for (BookList.Cell cell : list.cells()) {
            int left = l.left() + cell.x();
            int top = l.listY() + cell.y() - list.scroll();
            if (x >= left && x < left + cell.width() && y >= top && y < top + cell.height()) {
                return cell;
            }
        }
        return null;
    }

    /** The slot whose sign for casting a continuous spell is under the mouse; -1: none. */
    private int knobAt(double x, double y) {
        for (int i = 0; i < assigned.length; i++) {
            int left = l.knobX(l.slotX(i % SkillAssignment.SLOTS));
            int top = l.knobY(l.slotsY(i / SkillAssignment.SLOTS));
            if (x >= left && x < left + BookLayout.KNOB_WIDTH && y >= top && y < top + BookLayout.KNOB_HEIGHT && spellIn(i) != null && bar().canPressOnce(spellIn(i))) {
                return i;
            }
        }
        return -1;
    }

    /** The slot under the mouse, over all bars; -1: none. */
    private int slotAt(double x, double y) {
        for (int i = 0; i < assigned.length; i++) {
            if (inside(x, y, l.slotX(i % SkillAssignment.SLOTS), l.slotsY(i / SkillAssignment.SLOTS))) {
                return i;
            }
        }
        return -1;
    }

    private boolean inside(double x, double y, int left, int top) {
        return x >= left && x < left + l.slot() && y >= top && y < top + l.slot();
    }

    private SpellKey spellIn(int slot) {
        return slot < 0 || assigned[slot] == SkillAssignment.FREE ? null : spells.get(assigned[slot]);
    }

    @Override
    public boolean mouseClicked(double guiX, double guiY, int button) {
        double x = l.toBook(guiX);
        double y = l.toBook(guiY);
        if (super.mouseClicked(x, y, button)) {
            // a button that keeps the focus would be pressed again by the space bar
            if (getFocused() != search) {
                setFocused(null);
            }
            return true;
        }
        setFocused(null);
        int tabNumber = tabAt(x, y);
        if (tabNumber >= 0) {
            tab = tabs.get(tabNumber);
            lastMod = tab.mod;
            picking = null;
            list.toTop();
            open.clear();
            refresh();
            return true;
        }
        // the middle one and the ones at the side
        if (button > GLFW.GLFW_MOUSE_BUTTON_RIGHT) {
            mouseX = Mth.floor(x);
            mouseY = Mth.floor(y);
            return assign(InputConstants.Type.MOUSE.getOrCreate(button));
        }
        int knob = knobAt(x, y);
        if (knob >= 0 && button == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            select(spellIn(knob), false);
            pressOnce(selected, !SkillsConfig.pressOnce(selected));
            refresh();
            return true;
        }
        BookList.Cell cell = cellAt(x, y);
        if (cell != null && cell.spell() == null) {
            if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
                pick(cell.item());
            }
            return true;
        }
        int slot = cell == null ? slotAt(x, y) : -1;
        SpellKey spell = cell != null ? cell.spell() : spellIn(slot);
        if (button == GLFW.GLFW_MOUSE_BUTTON_RIGHT && spell != null) {
            select(spell, false);
            message = null;
            if (cell != null) {
                toggleHidden(spell);
            } else {
                remove(spell);
            }
            return true;
        }
        if (button != GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            return false;
        }
        if (spell == null) {
            if (slot >= 0 && chosen && selected != null) {
                put(selected, slot);
            }
            return slot >= 0;
        }
        select(spell, cell != null);
        message = null;
        refresh();
        if (hasShiftDown() && cell != null) {
            toFirstFree(spell);
        } else {
            grab = new Grab(spell, cell != null ? cell.slot() : slots.get(assigned[slot]), x, y);
        }
        return true;
    }

    @Override
    public boolean mouseDragged(double guiX, double guiY, int button, double dragX, double dragY) {
        double x = l.toBook(guiX);
        double y = l.toBook(guiY);
        if (grab != null && button == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            dragging |= Math.abs(x - grab.x) > DRAG || Math.abs(y - grab.y) > DRAG;
            return true;
        }
        return super.mouseDragged(x, y, button, l.toBook(dragX), l.toBook(dragY));
    }

    @Override
    public boolean mouseReleased(double guiX, double guiY, int button) {
        double x = l.toBook(guiX);
        double y = l.toBook(guiY);
        if (grab != null && button == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            Grab released = grab;
            boolean dragged = dragging;
            grab = null;
            dragging = false;
            int slot = slotAt(x, y);
            // the equipment may have changed meanwhile
            if (dragged && slot >= 0 && (spells.contains(released.spell) || released.spell.isControl()) && !released.spell.equals(spellIn(slot))) {
                put(released.spell, slot);
            }
            return true;
        }
        return super.mouseReleased(x, y, button);
    }

    @Override
    public boolean mouseScrolled(double guiX, double guiY, double scrollX, double scrollY) {
        double x = l.toBook(guiX);
        double y = l.toBook(guiY);
        if (x >= l.left() && x < l.left() + l.leftWidth()) {
            if (y >= l.listY() && y < l.listY() + l.listHeight()) {
                list.scroll(l, -(int) Math.signum(scrollY) * (tab != null && tab.controls() ? 2 * l.functionHeight() : l.pitch()));
                return true;
            }
            if (y >= l.valuesY() && y < l.valuesY() + valuesHeight()) {
                valuesScroll = Mth.clamp(valuesScroll - (int) Math.signum(scrollY) * l.line(), 0, valuesLimit);
                return true;
            }
        }
        return super.mouseScrolled(x, y, scrollX, scrollY);
    }

    // ------------------------------------------------------------------------------------------------ drawing

    @Override
    public void render(GuiGraphics g, int guiX, int guiY, float partialTick) {
        renderBackground(g, guiX, guiY, partialTick);
        int x = Mth.floor(l.toBook(guiX));
        int y = Mth.floor(l.toBook(guiY));
        mouseX = x;
        mouseY = y;
        g.pose().pushPose();
        g.pose().scale((float) l.scale(), (float) l.scale(), 1f);
        try {
            BookArt.cover(g, l);
            moveTabs(x, y);
            tabs(g, false);
            BookArt.pages(g, l);
            left(g);
            right(g, x, y);
            for (AbstractWidget widget : widgets) {
                widget.render(g, x, y, partialTick);
            }
            tabs(g, true);
            BookArt.blend();
            if (dragging) {
                BookArt.icon(g, x - 8, y - 8, grab.slot);
            } else {
                hovered(g, x, y);
            }
        } finally {
            g.pose().popPose();
        }
    }

    private void left(GuiGraphics g) {
        int x = l.left();
        int width = l.leftWidth();
        int searchX = search.getX();
        g.pose().pushPose();
        g.pose().translate(x, l.titleY(), 0);
        g.pose().scale(l.titleScale(), l.titleScale(), 1);
        int titleWidth = searchX - 4 - x;
        BookArt.text(g, font, title, 0, 0, titleWidth / l.titleScale(), BookArt.RED);
        g.pose().popPose();
        if (searchLabel()) {
            Component label = text("search");
            g.drawString(font, label, searchX - 4 - font.width(label), l.searchY() + 5, BookArt.INK, false);
        }
        if (tab != null) {
            Component subtitle = picking != null ? text("sign.title", bar().name(picking)) : Component.empty().append(tab.title).append(", ").append(count(tab));
            BookArt.text(g, font, picking != null || font.width(subtitle) <= titleWidth ? subtitle : tab.title, x, l.subtitleY(), titleWidth, BookArt.BROWN);
        }
        BookArt.rule(g, x, l.upperRuleY(), width);
        BookArt.rule(g, x, l.lowerRuleY(), width);
        drawList(g);
        details(g);
        if (spells.stream().allMatch(SpellKey::isControl)) {
            return;
        }
        int unplaced = unplaced();
        Component line = unplaced == 0 ? text("unplaced.none") : unplaced == 1 ? text("unplaced.one") : text("unplaced", unplaced);
        BookArt.text(g, font, line, x, l.unplacedY(), width, unplaced == 0 ? BookArt.BROWN : BookArt.ACTIVE);
    }

    /** There is room for the word before the search field; else it is in the field. */
    private boolean searchLabel() {
        return l.large() && font.width(title) * l.titleScale() + 12 + font.width(text("search")) <= l.leftWidth() - l.searchWidth();
    }

    private Component count(Tab of) {
        long count = of.controls() ? functions() : slots.stream().filter(slot -> slot.mod().equals(of.mod)).count();
        String key = of.controls() ? "count.functions" : "count.spells";
        return count == 1 ? text(key + ".one") : text(key, count);
    }

    private int functions() {
        return list.functions() > 0 ? list.functions() : ControlSource.all().size();
    }

    private void drawList(GuiGraphics g) {
        int left = l.left();
        int top = l.listY();
        int bottom = top + l.listHeight();
        if (list.cells().isEmpty()) {
            int y = top + 4;
            for (FormattedCharSequence line : BookArt.lines(font, text(query.isBlank() ? "empty" : "empty.search"), l.leftWidth(), 4)) {
                g.drawString(font, line, left, y, BookArt.BROWN, false);
                y += l.line();
            }
            return;
        }
        // two pixels more for the ring of the selected spell
        l.scissor(g, left - 2, top - 2, left + l.leftWidth() + 2, bottom + 2);
        for (BookList.Heading heading : list.headings()) {
            int y = top + heading.y() - list.scroll();
            if (y + heading.height() > top && y < bottom) {
                BookArt.text(g, font, heading.name(), left, y + (heading.height() - 7) / 2, heading.width(), heading.color());
            }
        }
        boolean items = false;
        for (BookList.Cell cell : list.cells()) {
            int x = left + cell.x();
            int y = top + cell.y() - list.scroll();
            if (y + cell.height() <= top || y >= bottom) {
                continue;
            }
            if (cell.spell() == null) {
                items = true;
                if (cell.item().isEmpty()) {
                    BookArt.keySign(g, x + (cell.width() - 16) / 2, y + (cell.height() - 16) / 2);
                } else {
                    g.renderFakeItem(cell.item(), x + (cell.width() - 16) / 2, y + (cell.height() - 16) / 2);
                }
            } else if (cell.name() != null) {
                function(g, cell, x, y);
            } else {
                BookArt.slot(g, l, x, y, cell.slot(), visible(cell.spell()), hidden(cell.spell()));
                KeyMapping own = SkillKeys.spellKey(cell.spell());
                if (own != null) {
                    BookArt.key(g, l, x, y, KeyLabels.of(own), keys.overlaps(own).same().isEmpty() ? BookArt.KEY : BookArt.KEY_TWICE);
                }
            }
        }
        if (items) {
            BookArt.afterItems(g);
        }
        for (BookList.Cell cell : list.cells()) {
            int y = top + cell.y() - list.scroll();
            if (cell.spell() != null && cell.spell().equals(selected) && y + cell.height() > top && y < bottom) {
                if (cell.name() == null) {
                    BookArt.ring(g, l, left + cell.x(), y, BookArt.WHITE);
                } else {
                    g.renderOutline(left + cell.x(), y, cell.width(), cell.height(), BookArt.INK);
                    g.renderOutline(left + cell.x() + 1, y + 1, cell.width() - 2, cell.height() - 2, BookArt.WHITE);
                }
            }
        }
        g.disableScissor();
        scrollBar(g, top, l.listHeight(), list.height(), list.scroll());
    }

    /** A function in the list: its sign, its name and the key it has in the controls; pale while it is in a slot that is to be seen. */
    private void function(GuiGraphics g, BookList.Cell cell, int x, int y) {
        int iconY = y + (cell.height() - 16) / 2;
        BookArt.icon(g, x + 3, iconY, cell.slot());
        String key = cell.slot().key();
        int keyWidth = key.isEmpty() ? 0 : PixelFont.width(key) + 4;
        if (!key.isEmpty()) {
            g.drawManaged(() -> PixelFont.draw(g, key, x + cell.width() - keyWidth, y + (cell.height() - PixelFont.HEIGHT) / 2, BookArt.KEY));
            BookArt.blend();
        }
        BookArt.text(g, font, cell.name(), x + 23, y + (cell.height() - 7) / 2, cell.width() - 27 - keyWidth, BookArt.INK);
        if (visible(cell.spell())) {
            BookArt.pale(g, x, y, cell.width(), cell.height());
        }
    }

    /** At the right edge of the left page, only if there is something to scroll. */
    private void scrollBar(GuiGraphics g, int top, int height, int content, int scroll) {
        if (content <= height) {
            return;
        }
        int x = l.left() + l.leftWidth() - 3;
        int size = Math.max(8, height * height / content);
        int y = top + (height - size) * scroll / (content - height);
        g.fill(x, top, x + 3, top + height, 0x40603A18);
        g.fill(x, y, x + 3, y + size, 0xFF6F3A20);
    }

    /** The slot of a spell or function as it looks, also without a place; null: it is not there. */
    private Slot slotOfSelected() {
        int i = spells.indexOf(selected);
        KeyMapping function = i < 0 && selected != null ? ControlSource.mapping(selected) : null;
        return i >= 0 ? slots.get(i) : function != null ? ControlSource.slot(function) : null;
    }

    /** The selected spell: name, origin, where it is, and what its mod says about it. */
    private void details(GuiGraphics g) {
        Slot slot = slotOfSelected();
        if (slot == null) {
            return;
        }
        int x = l.left();
        int width = l.leftWidth();
        BookArt.slot(g, l, x, l.detailY(), slot, false, false);
        int textX = x + l.slot() + 6;
        int textWidth = width - l.slot() - 6;
        int textY = l.detailY() + (l.slot() - 18) / 2;
        BookArt.text(g, font, BookArt.plain(bar().name(selected)), textX, textY, textWidth, BookArt.INK);
        BookArt.text(g, font, origin(selected, slot), textX, textY + 10, textWidth, selected.isControl() ? BookArt.CONTROLS_INK : BookArt.ink(slot.origin()));
        BookArt.text(g, font, where(selected, slot), x, l.placeY(), width, BookArt.BROWN);
        values(g, selected.isControl() ? function() : info(selected).values());
    }

    /** What there is to say about the selected function: its key in the controls, and why holding it may not work. */
    private List<Component> function() {
        KeyMapping mapping = ControlSource.mapping(selected);
        if (mapping == null) {
            return List.of();
        }
        List<Component> lines = new ArrayList<>();
        SpellBinding bound = ClientServices.HUD.bound(mapping);
        lines.add(text("function.key", bound == null ? text("function.none") : keyText(mapping)));
        if (bound != null && !bound.modifier().isEmpty()) {
            lines.add(text(l.large() ? "function.combination" : "function.combination.short"));
        }
        return lines;
    }

    private int valuesHeight() {
        return l.valuesHeight(holdButton.visible || signButton.visible);
    }

    /** Two beside each other where they are short enough; "Cooldown: 6 seconds" gets the name of the value in brown. */
    private void values(GuiGraphics g, List<Component> values) {
        int x = l.left();
        int top = l.valuesY();
        int width = l.leftWidth() - 5;
        int half = (width - 8) / 2;
        l.scissor(g, x, top, x + l.leftWidth(), top + valuesHeight());
        int column = 0;
        int y = 0;
        for (Component value : values) {
            Component line = BookArt.plain(value);
            boolean wide = font.width(line) > half;
            if (wide && column == 1) {
                column = 0;
                y += l.line();
            }
            int left = x + column * (half + 8);
            int lineY = top + y - valuesScroll;
            String string = line.getString();
            int colon = string.indexOf(": ");
            if (colon > 0 && font.width(line) <= width) {
                String name = string.substring(0, colon + 2);
                g.drawString(font, name, left, lineY, BookArt.BROWN, false);
                g.drawString(font, string.substring(colon + 2), left + font.width(name), lineY, BookArt.INK, false);
            } else {
                BookArt.text(g, font, line, left, lineY, width, BookArt.INK);
            }
            if (wide || column == 1) {
                column = 0;
                y += l.line();
            } else {
                column = 1;
            }
        }
        g.disableScissor();
        // without the gap below the last line
        int content = y + (column == 1 ? l.line() : 0) - (l.line() - 8);
        valuesLimit = Math.max(0, content - valuesHeight());
        valuesScroll = Math.min(valuesScroll, valuesLimit);
        scrollBar(g, top, valuesHeight(), content, valuesScroll);
    }

    private Component origin(SpellKey spell, Slot slot) {
        if (spell.isControl()) {
            KeyMapping mapping = ControlSource.mapping(spell);
            return mapping == null ? text("controls") : text("controls").copy().append(", ").append(Component.translatable(mapping.getCategory()));
        }
        String mod = tabs.stream().filter(t -> t.mod.equals(spell.mod())).map(t -> t.title.getString()).findFirst().orElse(spell.mod());
        return slot.origin() == Origin.UNKNOWN ? Component.literal(mod)
                : Component.literal(mod + ", ").append(text("origin." + slot.origin().name().toLowerCase(Locale.ROOT)));
    }

    /** "Bar 2, slot 3, key C". */
    private Component where(SpellKey spell, Slot slot) {
        int at = slotOf(spell);
        KeyMapping own = SkillKeys.spellKey(spell);
        MutableComponent line = Component.empty();
        if (hidden(spell) || at < 0) {
            line.append(text(hidden(spell) ? "where.hidden" : "where.none"));
        } else {
            int bar = at / SkillAssignment.SLOTS;
            line.append(text("where", bar + 1, at % SkillAssignment.SLOTS + 1));
            if (!shown(bar)) {
                line.append(", ").append(text("where.not_shown"));
            }
            KeyMapping key = BookKeys.ofSlot(at);
            if (!key.isUnbound()) {
                line.append(", ").append(text(keysOf(bar) ? "where.key" : "where.key.after", keyText(key)));
            } else if (own == null && !slot.key().isEmpty() && !spell.isControl()) {
                line.append(", ").append(text("where.key", keyName(slot.key())));
            }
        }
        return own == null || own.isUnbound() ? line : line.append(", ").append(text("where.key.own", keyText(own)));
    }

    /** The keys of the slots work for this bar right now: it is in the belt, or every bar has its own. */
    private static boolean keysOf(int bar) {
        return !HudscopeConfig.sharedKeys() || bar().placeOf(bar) == 0;
    }

    /** The short name of a key as text: the mouse symbols are only in the font of the slots. */
    private static Component keyName(String label) {
        MutableComponent name = Component.empty();
        for (char c : label.toCharArray()) {
            name.append(switch (c) {
                case PixelFont.MOUSE_LEFT -> Component.translatable("key.mouse.left");
                case PixelFont.MOUSE_RIGHT -> Component.translatable("key.mouse.right");
                case PixelFont.MOUSE_MIDDLE -> Component.translatable("key.mouse.middle");
                default -> Component.literal(String.valueOf(c));
            });
        }
        return name;
    }

    /** The key in the corner of a slot: the one of Hudscope, also on an empty slot; else the one of the spell itself, else the one of its mod. */
    private void slotKey(GuiGraphics g, int number, int x, int y) {
        SpellKey spell = spellIn(number);
        KeyMapping key = BookKeys.ofSlot(number);
        boolean works = keysOf(number / SkillAssignment.SLOTS);
        if (key.isUnbound()) {
            key = spell != null ? SkillKeys.spellKey(spell) : null;
            works = true;
        }
        if (key != null && !key.isUnbound()) {
            boolean twice = !keys.overlaps(key).same().isEmpty();
            BookArt.key(g, l, x, y, KeyLabels.of(key), !works ? BookArt.KEY_PALE : twice ? BookArt.KEY_TWICE : BookArt.KEY);
        } else if (spell != null && !spell.isControl()) {
            BookArt.key(g, l, x, y, slots.get(assigned[number]).key(), BookArt.KEY);
        }
    }

    /** The key of this slot works and does something else as well. */
    private boolean twice(int number) {
        KeyMapping key = BookKeys.ofSlot(number);
        return keysOf(number / SkillAssignment.SLOTS) && !key.isUnbound() && !keys.overlaps(key).same().isEmpty();
    }

    private void right(GuiGraphics g, int mouseX, int mouseY) {
        int target = dragging ? slotAt(mouseX, mouseY) : -1;
        for (int bar = 0; bar < SkillAssignment.BARS; bar++) {
            boolean shown = seen(bar);
            boolean active = HudscopeConfig.sharedKeys() && bar().placeOf(bar) == 0;
            Component name = text("bar", bar + 1);
            int nameY = l.barY(bar) + (l.barButtonHeight() - 7) / 2;
            g.drawString(font, name, l.right(), nameY, active ? BookArt.ACTIVE : shown ? BookArt.INK : BookArt.BROWN, false);
            // the pale slots and the button say it as well
            Component state = text(active ? "bar.active" : shown(bar) ? "bar.empty" : "bar.hidden");
            if ((!shown || active) && font.width(state) <= l.rightWidth() - l.barButtonWidth() - font.width(name) - 8) {
                g.drawString(font, state, l.right() + font.width(name) + 5, nameY, active ? BookArt.ACTIVE : BookArt.BROWN, false);
            }
            for (int i = 0; i < SkillAssignment.SLOTS; i++) {
                int number = bar * SkillAssignment.SLOTS + i;
                int x = l.slotX(i);
                int y = l.slotsY(bar);
                if (assigned[number] == SkillAssignment.FREE) {
                    BookArt.emptySlot(g, l, x, y);
                    slotKey(g, number, x, y);
                    if (!shown) {
                        BookArt.veil(g, l, x, y);
                    }
                } else {
                    Slot slot = slots.get(assigned[number]);
                    boolean taken = dragging && grab.spell.equals(spells.get(assigned[number]));
                    BookArt.slot(g, l, x, y, slot, false, false);
                    slotKey(g, number, x, y);
                    if (!shown || taken) {
                        BookArt.veil(g, l, x, y);
                    }
                }
            }
        }
        for (int i = 0; i < assigned.length; i++) {
            int x = l.slotX(i % SkillAssignment.SLOTS);
            int y = l.slotsY(i / SkillAssignment.SLOTS);
            if (i == target) {
                BookArt.ring(g, l, x, y, BookArt.GOLD);
            } else if (selected != null && selected.equals(spellIn(i))) {
                BookArt.ring(g, l, x, y, BookArt.WHITE);
            }
            if (i != target && twice(i)) {
                BookArt.twice(g, l, x, y);
            }
            SpellKey spell = spellIn(i);
            if (spell != null && bar().canPressOnce(spell)) {
                BookArt.knob(g, l, x, y, SkillsConfig.pressOnce(spell), !dragging && knobAt(mouseX, mouseY) == i);
            }
        }
        BookArt.rule(g, l.right(), l.rightRuleY(), l.rightWidth());
        keyRows(g);
        g.fill(l.right(), l.messageY(), l.right() + l.rightWidth(), l.messageY() + l.messageHeight(), warns() ? BookArt.WARNING : BookArt.MESSAGE);
        int y = l.messageY() + 3;
        for (FormattedCharSequence line : BookArt.lines(font, shownMessage(), l.rightWidth() - 10, l.messageLines())) {
            g.drawString(font, line, l.right() + 5, y, warns() ? BookArt.WHITE : BookArt.INK, false);
            y += 10;
        }
    }

    private void keyRows(GuiGraphics g) {
        int textY = l.nextBarY() + (l.keyRowHeight() - 7) / 2;
        if (l.large()) {
            g.drawString(font, text("keys"), l.right(), l.keyModeY() + (l.keyRowHeight() - 7) / 2, BookArt.INK, false);
        }
        if (!HudscopeConfig.sharedKeys()) {
            BookArt.text(g, font, text(l.large() ? "keys.own" : "keys.own.short"), l.right(), textY, l.rightWidth(), BookArt.BROWN);
            return;
        }
        int x = l.nextBarKeyX();
        int y = l.nextBarY();
        BookArt.text(g, font, text(l.large() ? "next.label" : "next.label.short"), l.right(), textY, x - l.right() - 4, BookArt.INK);
        KeyMapping key = SkillKeys.NEXT_BAR;
        boolean twice = !keys.overlaps(key).same().isEmpty();
        boolean hovered = onNextBarKey(mouseX, mouseY);
        g.fill(x, y, x + l.nextBarKeyWidth(), y + l.keyRowHeight(), twice ? BookArt.WARNING : hovered ? BookArt.WHITE : BookArt.EDGE);
        g.fill(x + 1, y + 1, x + l.nextBarKeyWidth() - 1, y + l.keyRowHeight() - 1, BookArt.PALE_PAPER);
        String label = KeyLabels.of(key);
        if (!label.isEmpty()) {
            g.drawManaged(() -> PixelFont.draw(g, label, x + (l.nextBarKeyWidth() - PixelFont.width(label)) / 2, y + (l.keyRowHeight() - PixelFont.HEIGHT) / 2,
                    twice ? BookArt.KEY_TWICE : BookArt.KEY));
            BookArt.blend();
        }
    }

    private boolean warns() {
        return message != null && message.warning();
    }

    /** The message in the form that fits; both are to be read as a whole. */
    private Component shownMessage() {
        BookMessage now = message != null ? message : BookMessage.of(tab != null && tab.controls() ? "hint.controls" : "hint");
        return font.split(now.full(), l.rightWidth() - 10).size() <= l.messageLines() ? now.full() : now.brief();
    }

    // ---- bookmarks

    /** How wide a bookmark is when it is open: icon, name and number of spells. */
    private int openWidth(Tab of) {
        return TAB_ICON + 16 + 6 + Math.max(font.width(of.title), font.width(count(of))) + 8;
    }

    /** The part of a closed bookmark that is to be seen. */
    private int closedWidth(Tab of) {
        return l.tabOut(of.equals(tab)) + 6;
    }

    /** There is room on the left of the book for the open bookmark; else it opens over the page. */
    private boolean opensLeft(Tab of) {
        return l.x() + 6 - openWidth(of) >= 1;
    }

    private float openness(Tab of) {
        return open.getOrDefault(of.mod, 0f);
    }

    /** The bookmark under the mouse; -1: none. An open one over the page only counts where it was before, so the page stays in reach. */
    private int tabAt(double x, double y) {
        for (int i = tabs.size() - 1; i >= 0; i--) {
            Tab t = tabs.get(i);
            int top = l.tabY(i, tabs.size());
            int right = l.x() + 6;
            float width = opensLeft(t) ? Mth.lerp(openness(t), closedWidth(t), openWidth(t)) : closedWidth(t);
            if (x >= right - width && x < right && y >= top && y < top + BookLayout.TAB_HEIGHT) {
                return i;
            }
        }
        return -1;
    }

    private void moveTabs(int mouseX, int mouseY) {
        long now = Util.getMillis();
        float step = Math.min(1f, (now - lastFrame) / TAB_MILLIS);
        lastFrame = now;
        int over = dragging ? -1 : tabAt(mouseX, mouseY);
        for (int i = 0; i < tabs.size(); i++) {
            float to = i == over ? 1f : 0f;
            float is = openness(tabs.get(i));
            open.put(tabs.get(i).mod, is < to ? Math.min(to, is + step) : Math.max(to, is - step));
        }
    }

    /** @param overPage the open ones that lie over the page, else all others, which go under it */
    private void tabs(GuiGraphics g, boolean overPage) {
        for (int i = 0; i < tabs.size(); i++) {
            Tab t = tabs.get(i);
            float openness = openness(t);
            boolean over = openness > 0 && !opensLeft(t);
            if (over != overPage) {
                continue;
            }
            int closed = closedWidth(t);
            int width = Mth.ceil(Mth.lerp(openness, closed, openWidth(t)));
            int x = l.x() + 6 - (over ? closed : width);
            int y = l.tabY(i, tabs.size());
            BookArt.tab(g, x, y, over ? width : width + 4, t.equals(tab), over);
            int iconX = x + Math.min(TAB_ICON, closed - 18);
            symbol(g, t, iconX, y + 5);
            int textWidth = width - (iconX - x) - 16 - 6 - (over ? 4 : 2);
            if (openness > 0.3f && textWidth > 0) {
                int color = t.equals(tab) ? BookArt.INK : BookArt.WHITE;
                l.scissor(g, x, y, x + width - 2, y + BookLayout.TAB_HEIGHT);
                g.drawString(font, t.title, iconX + 22, y + 5, color, false);
                g.drawString(font, count(t), iconX + 22, y + 15, color, false);
                g.disableScissor();
            }
        }
    }

    private void symbol(GuiGraphics g, Tab of, int x, int y) {
        if (of.picture != null) {
            BookArt.picture(g, of.picture, x, y);
            return;
        }
        if (!of.item.isEmpty()) {
            BookArt.item(g, of.item, x, y);
            return;
        }
        Slot first = slots.stream().filter(slot -> slot.mod().equals(of.mod) && slot.icon() != null).findFirst().orElse(null);
        if (first != null) {
            BookArt.icon(g, x, y, first);
        } else {
            BookArt.keySign(g, x, y);
        }
    }

    // ---- under the mouse

    private void hovered(GuiGraphics g, int x, int y) {
        int knob = knobAt(x, y);
        if (knob >= 0) {
            setTooltipForNextRenderPass(font.split(text(SkillsConfig.pressOnce(spellIn(knob)) ? "knob.once" : "knob.hold"), TOOLTIP_WIDTH));
            return;
        }
        BookList.Cell cell = cellAt(x, y);
        int slot = cell == null ? slotAt(x, y) : -1;
        if (cell != null) {
            int left = l.left() + cell.x();
            int top = l.listY() + cell.y() - list.scroll();
            l.scissor(g, l.left() - 2, l.listY() - 2, l.left() + l.leftWidth() + 2, l.listY() + l.listHeight() + 2);
            boolean framed = cell.spell() != null && cell.name() == null;
            g.renderOutline(framed ? left - 1 : left, framed ? top - 1 : top, cell.width() + (framed ? 2 : 0), cell.height() + (framed ? 2 : 0), BookArt.WHITE);
            g.disableScissor();
            if (cell.spell() != null) {
                tooltip(cell.spell(), cell.slot(), -1);
            } else {
                setTooltipForNextRenderPass(cell.item().isEmpty() ? text("sign.none") : cell.item().getHoverName());
            }
        } else if (slot >= 0) {
            BookArt.outline(g, l, l.slotX(slot % SkillAssignment.SLOTS), l.slotsY(slot / SkillAssignment.SLOTS), BookArt.WHITE);
            SpellKey spell = spellIn(slot);
            tooltip(spell, spell != null ? slots.get(assigned[slot]) : null, slot);
        } else if (onNextBarKey(x, y)) {
            List<Component> lines = new ArrayList<>();
            KeyMapping key = SkillKeys.NEXT_BAR;
            lines.add(Component.translatable(key.getName()));
            lines.add((key.isUnbound() ? text("tooltip.no_key") : text("where.key", keyText(key))).copy().withStyle(ChatFormatting.GRAY));
            overlaps(lines, key);
            lines.add(text("tooltip.press").copy().withStyle(ChatFormatting.DARK_GRAY));
            show(lines);
        }
    }

    /** What else a key does, all of it. */
    private void overlaps(List<Component> lines, KeyMapping key) {
        if (key == null) {
            return;
        }
        KeyOverlaps overlaps = keys.overlaps(key);
        if (!overlaps.same().isEmpty()) {
            lines.add(text("tooltip.twice", keyText(key)).copy().withStyle(ChatFormatting.RED));
            overlaps.same().forEach(name -> lines.add(Component.literal(" ").append(name).withStyle(ChatFormatting.RED)));
        }
        if (!overlaps.hotbar().isEmpty()) {
            lines.add(text("tooltip.hotbar", keyText(key)).copy().withStyle(ChatFormatting.YELLOW));
            overlaps.hotbar().forEach(name -> lines.add(Component.literal(" ").append(name).withStyle(ChatFormatting.YELLOW)));
        }
        if (!overlaps.held().isEmpty()) {
            lines.add(text("tooltip.held", keyText(key)).copy().withStyle(ChatFormatting.YELLOW));
            overlaps.held().forEach(name -> lines.add(Component.literal(" ").append(name).withStyle(ChatFormatting.YELLOW)));
        }
    }

    private void show(List<Component> lines) {
        List<FormattedCharSequence> split = new ArrayList<>();
        for (Component line : lines) {
            split.addAll(line.getString().isEmpty() ? List.of(FormattedCharSequence.EMPTY) : font.split(line, TOOLTIP_WIDTH));
        }
        setTooltipForNextRenderPass(split);
    }

    /**
     * The whole text of the mod, then the mod, where the spell is, its keys with what they do besides, and what a key or click does.
     *
     * @param spell  null: an empty slot
     * @param number the slot under the mouse, over all bars; -1: in the list
     */
    private void tooltip(SpellKey spell, Slot slot, int number) {
        List<Component> lines = new ArrayList<>();
        KeyMapping key = number >= 0 && keysOf(number / SkillAssignment.SLOTS) ? BookKeys.ofSlot(number) : null;
        if (spell == null) {
            KeyMapping own = BookKeys.ofSlot(number);
            lines.add(text("where", number / SkillAssignment.SLOTS + 1, number % SkillAssignment.SLOTS + 1));
            lines.add((own.isUnbound() ? text("tooltip.no_key") : text(key != null ? "where.key" : "where.key.after", keyText(own))).copy().withStyle(ChatFormatting.GRAY));
        } else {
            lines.addAll(spell.isControl() ? List.of() : info(spell).text());
            if (lines.isEmpty()) {
                lines.add(bar().name(spell));
            }
            lines.add(CommonComponents.EMPTY);
            lines.add(where(spell, slot).copy().withStyle(ChatFormatting.GRAY));
        }
        overlaps(lines, key);
        KeyMapping own = spell != null ? SkillKeys.spellKey(spell) : null;
        overlaps(lines, own);
        if (spell == null || !spell.isControl() || number >= 0) {
            lines.add(text("tooltip.press").copy().withStyle(ChatFormatting.DARK_GRAY));
        }
        if (spell != null) {
            if (hidden(spell)) {
                lines.add(text("tooltip.show").copy().withStyle(ChatFormatting.DARK_GRAY));
            }
            lines.add(origin(spell, slot).copy().withStyle(ChatFormatting.BLUE, ChatFormatting.ITALIC));
        }
        show(lines);
    }
}
