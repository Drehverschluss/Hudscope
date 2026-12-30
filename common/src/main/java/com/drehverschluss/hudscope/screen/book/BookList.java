package com.drehverschluss.hudscope.screen.book;

import com.drehverschluss.hudscope.compat.HudSources;
import com.drehverschluss.hudscope.compat.controls.ControlSource;
import com.drehverschluss.hudscope.config.SkillsConfig;
import com.drehverschluss.hudscope.skill.SpellKey;
import com.drehverschluss.hudscope.state.HudState.Skills.Origin;
import com.drehverschluss.hudscope.state.HudState.Skills.Slot;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * What the left page lists, as far as it matches the search: the spells of a mod by their origin, the functions of the controls screen by
 * their category, or all items (to choose the sign of a function). Places are counted from the corner of the list.
 */
final class BookList {
    /** The origins in the order of the list. */
    private static final List<Origin> ORIGINS = List.of(Origin.CLASS, Origin.WEAPON, Origin.RELIC, Origin.ARMOR, Origin.UNKNOWN);
    /** Room for the scroll bar. */
    static final int SCROLL_BAR = 6;

    /** @param width room for the name */
    record Heading(int y, int height, int width, Component name, int color) {}

    /**
     * @param spell a spell or function; null: an item
     * @param name  written beside the icon; null: only the icon
     * @param item  the item to choose; empty with {@code spell == null}: none, the plain sign
     */
    record Cell(int x, int y, int width, int height, SpellKey spell, Slot slot, Component name, ItemStack item) {}

    private record Named(Item item, String name) {}

    private List<Heading> headings = List.of();
    private List<Cell> cells = List.of();
    private int height;
    private int scroll;
    /** What the functions or items in the list were made from; they only change with it. */
    private Object made;
    private List<Named> items;
    private int functions;

    List<Heading> headings() {
        return headings;
    }

    List<Cell> cells() {
        return cells;
    }

    int height() {
        return height;
    }

    int scroll() {
        return scroll;
    }

    void toTop() {
        scroll = 0;
    }

    void scroll(BookLayout l, int by) {
        scroll = Mth.clamp(scroll + by, 0, Math.max(0, height - l.listHeight()));
    }

    /** How many functions there are, without the search. */
    int functions() {
        return functions;
    }

    private void set(BookLayout l, List<Heading> headings, List<Cell> cells) {
        this.headings = headings;
        this.cells = cells;
        height = cells.isEmpty() ? 0 : cells.getLast().y + cells.getLast().height;
        scroll(l, 0);
    }

    private static boolean matches(String name, String query) {
        return query.isBlank() || name.toLowerCase(Locale.ROOT).contains(query.strip().toLowerCase(Locale.ROOT));
    }

    void spells(BookLayout l, String mod, List<Slot> slots, String query) {
        made = null;
        List<Heading> lines = new ArrayList<>();
        List<Cell> found = new ArrayList<>();
        // twice: with the scroll bar there may be less room
        for (int room = l.leftWidth(); ; room -= SCROLL_BAR) {
            int columns = Math.max(1, (room - l.groupWidth() + l.pitch() - l.slot()) / l.pitch());
            int y = 0;
            lines.clear();
            found.clear();
            for (Origin origin : ORIGINS) {
                int n = 0;
                for (Slot slot : slots) {
                    SpellKey spell = new SpellKey(slot.mod(), slot.spell());
                    if (!slot.mod().equals(mod) || slot.origin() != origin || !query.isBlank() && !matches(HudSources.skills().name(spell).getString(), query)) {
                        continue;
                    }
                    if (n == 0) {
                        lines.add(new Heading(y, l.slot(), l.groupWidth() - 4, Component.translatable("hudscope.book.origin." + origin.name().toLowerCase(Locale.ROOT)),
                                BookArt.ink(origin)));
                    }
                    found.add(new Cell(l.groupWidth() + n % columns * l.pitch(), y + n / columns * l.pitch(), l.slot(), l.slot(), spell, slot, null, ItemStack.EMPTY));
                    n++;
                }
                y += (n + columns - 1) / columns * l.pitch();
            }
            if (y - l.pitch() + l.slot() <= l.listHeight() || room < l.leftWidth()) {
                break;
            }
        }
        set(l, lines, found);
    }

    /** The functions of the controls screen in its order; the search also looks at the categories. */
    void functions(BookLayout l, String query) {
        Minecraft mc = Minecraft.getInstance();
        List<Object> from = List.of("functions", l, query, System.identityHashCode(SkillsConfig.places()), mc.options.keyMappings.length,
                mc.getLanguageManager().getSelected());
        if (from.equals(made)) {
            return;
        }
        made = from;
        List<Heading> lines = new ArrayList<>();
        List<Cell> found = new ArrayList<>();
        int columns = l.functionColumns();
        int width = (l.leftWidth() - SCROLL_BAR - (columns - 1) * 4) / columns;
        int y = 0;
        int n = 0;
        String category = null;
        List<KeyMapping> all = ControlSource.all();
        functions = all.size();
        for (KeyMapping mapping : all) {
            Component group = Component.translatable(mapping.getCategory());
            Component name = Component.translatable(mapping.getName());
            if (!matches(name.getString(), query) && !matches(group.getString(), query)) {
                continue;
            }
            if (!Objects.equals(category, mapping.getCategory())) {
                category = mapping.getCategory();
                y += (n + columns - 1) / columns * l.functionHeight();
                n = 0;
                lines.add(new Heading(y, l.categoryHeight(), l.leftWidth() - SCROLL_BAR, group, BookArt.CONTROLS_INK));
                y += l.categoryHeight();
            }
            found.add(new Cell(n % columns * (width + 4), y + n / columns * l.functionHeight(), width, l.functionHeight(), SpellKey.control(mapping.getName()),
                    ControlSource.slot(mapping), name, ItemStack.EMPTY));
            n++;
        }
        set(l, lines, found);
    }

    /** All items by name or id, after a first cell without one. */
    void items(BookLayout l, String query) {
        List<Object> from = List.of("items", l, query);
        if (from.equals(made)) {
            return;
        }
        made = from;
        if (items == null) {
            items = new ArrayList<>();
            for (Item item : BuiltInRegistries.ITEM) {
                if (item != Items.AIR) {
                    items.add(new Named(item, item.getDescription().getString() + " " + BuiltInRegistries.ITEM.getKey(item)));
                }
            }
        }
        List<Cell> found = new ArrayList<>();
        int size = l.functionHeight();
        int columns = (l.leftWidth() - SCROLL_BAR) / size;
        found.add(new Cell(0, 0, size, size, null, null, null, ItemStack.EMPTY));
        for (Named named : items) {
            if (matches(named.name, query)) {
                int i = found.size();
                found.add(new Cell(i % columns * size, i / columns * size, size, size, null, null, null, new ItemStack(named.item)));
            }
        }
        set(l, List.of(), found);
    }
}
