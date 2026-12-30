package com.drehverschluss.hudscope.screen;

import com.drehverschluss.hudscope.config.HudscopeConfig;
import com.drehverschluss.hudscope.layer.LayerNames;
import com.drehverschluss.hudscope.layer.LayerPart;
import com.drehverschluss.hudscope.layer.LayerPlacement;
import com.drehverschluss.hudscope.layer.LayerRules;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Checkbox;
import net.minecraft.client.gui.components.ContainerObjectSelectionList;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.narration.NarratableEntry;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/**
 * The list of the displays of the game and other mods, opened from the layout editor: by mod, with a search. A ticked one has a frame in the
 * editor; a changed one always has. The buttons hide or show one and put it back. Mods that draw without a HUD layer are named at the end.
 */
public final class LayerListScreen extends Screen {
    private static final int TOP = 8;
    private static final int GAP = 4;
    private static final int BUTTON_HEIGHT = 20;
    private static final int ROW_HEIGHT = 24;
    private static final int MOST_WIDTH = 400;
    private static final int DONE_WIDTH = 150;
    private static final int HIDE_WIDTH = 76;
    private static final int RESET_WIDTH = 86;
    private static final int HEADING = 0xFFF2D25C;
    private static final int TEXT = 0xFFFFFFFF;
    private static final int GREY = 0xFFA0A0A0;

    private final LayoutEditorScreen editor;
    private EditBox search;
    private Rows rows;
    private String wanted = "";
    /** Ticked last, it is selected in the editor. */
    private ResourceLocation ticked;
    private boolean back;

    LayerListScreen(LayoutEditorScreen editor) {
        super(Component.translatable("hudscope.layers.title"));
        this.editor = editor;
    }

    @Override
    protected void init() {
        int inner = Math.min(MOST_WIDTH, width - 2 * GAP);
        int y = TOP + font.lineHeight + GAP;
        int hint = font.split(Component.translatable("hudscope.layers.hint"), inner).size() * (font.lineHeight + 1);
        search = new EditBox(font, (width - inner) / 2, y + hint + GAP, inner, BUTTON_HEIGHT, Component.translatable("hudscope.layers.search"));
        search.setValue(wanted);
        search.setResponder(text -> {
            wanted = text;
            rows.fill();
            rows.setScrollAmount(0);
        });
        addRenderableWidget(search);
        int top = search.getBottom() + GAP;
        int bottom = height - BUTTON_HEIGHT - 2 * GAP;
        rows = new Rows(minecraft, width, bottom - top, top, inner);
        addRenderableWidget(rows);
        addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, button -> onClose())
                .bounds((width - DONE_WIDTH) / 2, height - BUTTON_HEIGHT - GAP, DONE_WIDTH, BUTTON_HEIGHT).build());
        setInitialFocus(search);
    }

    /** The server sets these displays from now on. */
    @Override
    public void tick() {
        if (HudscopeConfig.fixed(HudscopeConfig.LAYERS)) {
            onClose();
        }
    }

    @Override
    public void onClose() {
        back = true;
        LayerPart part = ticked != null ? new LayerPart(ticked) : null;
        editor.select(part != null && LayerEditing.parts().contains(part) ? part : null);
        minecraft.setScreen(editor);
    }

    @Override
    public void removed() {
        // closed by something else, for example the end of the world
        if (!back) {
            editor.finish();
        }
        back = false;
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        if (search.getValue().isEmpty()) {
            // the field has the focus from the start, and then the game shows no hint
            g.drawString(font, search.getMessage(), search.getX() + 12, search.getY() + (BUTTON_HEIGHT - 8) / 2, 0xFF707070, false);
        }
        g.drawCenteredString(font, title, width / 2, TOP, TEXT);
        int y = TOP + font.lineHeight + GAP;
        for (var line : font.split(Component.translatable("hudscope.layers.hint"), Math.min(MOST_WIDTH, width - 2 * GAP))) {
            g.drawCenteredString(font, line, width / 2, y, GREY);
            y += font.lineHeight + 1;
        }
    }

    /** What is different about it; empty: nothing. */
    private static Component state(ResourceLocation id) {
        LayerPlacement p = HudscopeConfig.layer(id);
        List<Component> parts = new ArrayList<>();
        if (LayerRules.hidden(id)) {
            parts.add(Component.translatable("hudscope.editor.hidden"));
        }
        if (p.moved() && p.scale() == 1) {
            parts.add(Component.translatable("hudscope.layers.moved"));
        } else if (p.moved()) {
            parts.add(Component.translatable("hudscope.editor.percent", Math.round(p.scale() * 100)));
        }
        if (!LayerEditing.seen(new LayerPart(id))) {
            parts.add(Component.translatable("hudscope.editor.not_seen"));
        }
        Component text = Component.empty();
        for (Component part : parts) {
            text = text.getString().isEmpty() ? part : text.copy().append(" · ").append(part);
        }
        return text;
    }

    /** For tests: the names in the list as they are shown, the headings with "# " in front. */
    public List<String> lines() {
        return rows.children().stream().map(Row::text).toList();
    }

    private final class Rows extends ContainerObjectSelectionList<Row> {
        private final int rowWidth;

        Rows(Minecraft minecraft, int width, int height, int y, int inner) {
            super(minecraft, width, height, y, ROW_HEIGHT);
            this.rowWidth = inner - 16;
            fill();
        }

        void fill() {
            clearEntries();
            String text = wanted.trim().toLowerCase(Locale.ROOT);
            String mod = null;
            for (ResourceLocation id : LayerRules.movable()) {
                String name = LayerNames.mod(id);
                if (!text.isEmpty() && !(name + " " + LayerNames.name(id).getString() + " " + id).toLowerCase(Locale.ROOT).contains(text)) {
                    continue;
                }
                if (!name.equals(mod)) {
                    mod = name;
                    addEntry(new Heading(Component.literal(name)));
                }
                addEntry(new Layer(id));
            }
            for (String name : LayerRules.withoutLayer()) {
                if (text.isEmpty() || name.toLowerCase(Locale.ROOT).contains(text)) {
                    addEntry(new Heading(Component.literal(name)));
                    addEntry(new Note(Component.translatable("hudscope.layers.own_settings")));
                }
            }
            if (children().isEmpty()) {
                addEntry(new Note(Component.translatable(LayerRules.movable().isEmpty() ? "hudscope.layers.none" : "hudscope.layers.not_found")));
            }
        }

        @Override
        public int getRowWidth() {
            return rowWidth;
        }

        @Override
        protected int getScrollbarPosition() {
            return (getWidth() + rowWidth) / 2 + 6;
        }
    }

    private abstract static class Row extends ContainerObjectSelectionList.Entry<Row> {
        abstract String text();
    }

    private final class Heading extends Row {
        private final Component name;

        Heading(Component name) {
            this.name = name;
        }

        @Override
        public void render(GuiGraphics g, int index, int top, int left, int w, int h, int mouseX, int mouseY, boolean hover, float partialTick) {
            g.drawString(font, name, left, top + h - font.lineHeight - 1, HEADING);
            g.fill(left, top + h, left + w, top + h + 1, 0x60F2D25C);
        }

        @Override
        String text() {
            return "# " + name.getString();
        }

        @Override
        public List<? extends GuiEventListener> children() {
            return List.of();
        }

        @Override
        public List<? extends NarratableEntry> narratables() {
            return List.of();
        }
    }

    private final class Note extends Row {
        private final Component note;

        Note(Component note) {
            this.note = note;
        }

        @Override
        public void render(GuiGraphics g, int index, int top, int left, int w, int h, int mouseX, int mouseY, boolean hover, float partialTick) {
            g.drawString(font, note, left + GAP, top + (h - font.lineHeight) / 2 + 1, GREY);
        }

        @Override
        String text() {
            return note.getString();
        }

        @Override
        public List<? extends GuiEventListener> children() {
            return List.of();
        }

        @Override
        public List<? extends NarratableEntry> narratables() {
            return List.of();
        }
    }

    private final class Layer extends Row {
        private final ResourceLocation id;
        private Checkbox show;
        private final Button hide;
        private final Button reset;
        private boolean changed;

        Layer(ResourceLocation id) {
            this.id = id;
            LayerPart part = new LayerPart(id);
            hide = Button.builder(CommonComponents.EMPTY, button -> {
                editor.toggleHidden(part);
                refresh();
            }).size(HIDE_WIDTH, BUTTON_HEIGHT).build();
            reset = Button.builder(Component.translatable("hudscope.editor.menu.reset"), button -> {
                editor.resetPart(part);
                refresh();
            }).size(RESET_WIDTH, BUTTON_HEIGHT).build();
            refresh();
        }

        private void refresh() {
            changed = LayerRules.changed(id);
            hide.setMessage(Component.translatable(LayerRules.hidden(id) ? "hudscope.editor.menu.show" : "hudscope.editor.menu.hide"));
            reset.active = changed;
            show = Checkbox.builder(CommonComponents.EMPTY, font).selected(changed || LayerEditing.chosen(id)).onValueChange((box, on) -> {
                LayerEditing.choose(id, on);
                ticked = on ? id : id.equals(ticked) ? null : ticked;
            }).tooltip(Tooltip.create(tooltip())).build();
            show.active = !changed;
        }

        private Component tooltip() {
            Component text = Component.literal(id.toString());
            return changed ? text.copy().append("\n").append(Component.translatable("hudscope.layers.always")) : text;
        }

        @Override
        public void render(GuiGraphics g, int index, int top, int left, int w, int h, int mouseX, int mouseY, boolean hover, float partialTick) {
            int y = top + (h - BUTTON_HEIGHT) / 2 + 1;
            reset.setPosition(left + w - RESET_WIDTH, y);
            hide.setPosition(reset.getX() - GAP - HIDE_WIDTH, y);
            show.setPosition(left, top + (h - show.getHeight()) / 2 + 1);
            for (AbstractWidget widget : List.of(show, hide, reset)) {
                widget.render(g, mouseX, mouseY, partialTick);
            }
            int x = left + show.getWidth() + GAP;
            int room = hide.getX() - GAP - x;
            Component state = state(id);
            boolean one = state.getString().isEmpty();
            int line = top + (h - font.lineHeight) / 2 + 1;
            text(g, LayerNames.name(id), x, one ? line : line - 5, room, TEXT);
            if (!one) {
                text(g, state, x, line + 5, room, GREY);
            }
            if (hover && mouseX >= x && mouseX < hide.getX() - GAP) {
                setTooltipForNextRenderPass(minecraft.font.split(tooltip(), 200));
            }
        }

        private void text(GuiGraphics g, Component text, int x, int y, int room, int color) {
            String full = text.getString();
            g.drawString(font, font.width(full) <= room ? full : font.plainSubstrByWidth(full, room - font.width("...")) + "...", x, y, color);
        }

        /** The name belongs to the box. */
        @Override
        public boolean mouseClicked(double mouseX, double mouseY, int button) {
            if (super.mouseClicked(mouseX, mouseY, button)) {
                return true;
            }
            if (button == 0 && show.active && mouseX >= show.getX() && mouseX < hide.getX() - GAP) {
                show.playDownSound(minecraft.getSoundManager());
                show.onPress();
                return true;
            }
            return false;
        }

        @Override
        String text() {
            String state = state(id).getString();
            return LayerNames.name(id).getString() + (state.isEmpty() ? "" : " (" + state + ")") + " [" + id + "]";
        }

        @Override
        public List<? extends GuiEventListener> children() {
            return List.of(show, hide, reset);
        }

        @Override
        public List<? extends NarratableEntry> narratables() {
            return List.of(show, hide, reset);
        }
    }
}
