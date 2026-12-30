package com.drehverschluss.hudscope.screen;

import com.drehverschluss.hudscope.config.ConfigKey;
import com.drehverschluss.hudscope.config.ConfigSpec;
import com.drehverschluss.hudscope.config.ConfigValues;
import com.drehverschluss.hudscope.config.EffectPosition;
import com.drehverschluss.hudscope.config.HudscopeConfig;
import com.drehverschluss.hudscope.layout.HudPart;
import com.drehverschluss.hudscope.platform.ClientServices;
import com.drehverschluss.hudscope.theme.ThemeManager;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.ContainerObjectSelectionList;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.narration.NarratableEntry;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;

/**
 * The settings of the config screen, built from {@link HudscopeConfig#SPEC}: a heading for every section, a row for every key. The kind
 * of the key decides about the widget, so a new key needs no code here, only its texts ({@link ConfigTexts}).
 */
final class ConfigList extends ContainerObjectSelectionList<ConfigList.Row> {
    private static final int ROW_HEIGHT = 22;
    private static final int WIDGET_HEIGHT = 20;
    private static final int WIDGET_WIDTH = 126;
    /** Free space for the scroll bar, on both sides. */
    private static final int MARGIN = 10;
    private static final int TEXT = 0xFFFFFFFF;
    private static final int TEXT_INACTIVE = 0xFFA0A0A0;
    private static final int HEADING = 0xFFF2D25C;

    /** @param layout opens the layout editor; it stands where the section {@code layout} is */
    ConfigList(Minecraft minecraft, int x, int y, int width, int height, Button layout) {
        super(minecraft, width, height, y, ROW_HEIGHT);
        setX(x);
        for (ConfigSpec.Section section : HudscopeConfig.SPEC.sections()) {
            if (section.name().equals(HudscopeConfig.LAYOUT_SECTION)) {
                // the layout has the editor instead of rows; "Defaults" resets it with the rest
                addEntry(new Heading(ConfigTexts.section(section)));
                addEntry(new Wide(layout));
                continue;
            }
            addEntry(new Heading(ConfigTexts.section(section)));
            // the layers of other mods are in the editor too
            HudscopeConfig.SPEC.keysOf(section.name()).stream().filter(key -> key != HudscopeConfig.LAYERS).forEach(this::addSetting);
        }
    }

    /** A heading and two buttons side by side. The left one gets the width the right one leaves. */
    void addButtons(Component heading, Button left, Button right) {
        addEntry(new Heading(heading));
        addEntry(new Buttons(left, right));
    }

    @Override
    public int getRowWidth() {
        return width - 2 * MARGIN;
    }

    /** Vanilla moves the rows 2 px to the right. */
    @Override
    public int getRowLeft() {
        return getX() + MARGIN;
    }

    @Override
    protected int getScrollbarPosition() {
        return getRight() - SCROLLBAR_WIDTH;
    }

    private void addSetting(ConfigKey<?> key) {
        Component name = ConfigTexts.name(key);
        switch (key) {
            case ConfigKey.Bool k -> addEntry(new Setting(k, name, CycleButton.onOffBuilder(HudscopeConfig.get(k)).displayOnlyValue()
                    .create(0, 0, WIDGET_WIDTH, WIDGET_HEIGHT, name, (button, value) -> set(k, value))));
            case ConfigKey.Choice<?> k -> addEntry(new Setting(k, name, choice(k, name)));
            case ConfigKey.Int k -> addEntry(new Setting(k, name,
                    new NumberSlider(WIDGET_WIDTH, WIDGET_HEIGHT, k, k.slider(), HudscopeConfig.get(k), value -> set(k, (int) value))));
            case ConfigKey.Num k -> addEntry(new Setting(k, name,
                    new NumberSlider(WIDGET_WIDTH, WIDGET_HEIGHT, k, k.slider(), HudscopeConfig.get(k), value -> set(k, value))));
            case ConfigKey.IdList k -> {
                addEntry(new Setting(k, name, null));
                addEntry(new Setting(k, null, new IdListBox(minecraft.font, getRowWidth() - 2, WIDGET_HEIGHT - 2, name, HudscopeConfig.get(k),
                        knownIds(k), value -> set(k, value))));
            }
            case ConfigKey.ThemeId k -> addEntry(new Setting(k, name, theme(k, name)));
            case ConfigKey.ThemeMap k -> {
                addEntry(new Setting(k, name, null));
                addEntry(new Setting(k, null, new ThemeMapBox(minecraft.font, getRowWidth() - 2, WIDGET_HEIGHT - 2, name, HudscopeConfig.get(k),
                        dimensions(), ThemeManager.themes().keySet(), value -> set(k, value))));
            }
            default -> addEntry(new Setting(key, name, null));
        }
    }

    private <E extends Enum<E>> CycleButton<E> choice(ConfigKey.Choice<E> key, Component name) {
        ConfigKey.PlacementKey block = HudscopeConfig.effectsLayoutKey(key);
        if (block != null) {
            @SuppressWarnings("unchecked")
            CycleButton<E> effects = (CycleButton<E>) effectPosition((ConfigKey.Choice<EffectPosition>) key, block, name);
            return effects;
        }
        return CycleButton.<E>builder(ConfigTexts::choice).withValues(key.allowed()).withInitialValue(HudscopeConfig.get(key)).displayOnlyValue()
                .create(0, 0, WIDGET_WIDTH, WIDGET_HEIGHT, name, (button, value) -> set(key, value));
    }

    /**
     * Position of an effect block: "Free (editor)" only while the block has a place of its own in the layout (only the editor detaches
     * it); another value attaches it again where that value puts it.
     */
    private CycleButton<EffectPosition> effectPosition(ConfigKey.Choice<EffectPosition> key, ConfigKey.PlacementKey block, Component name) {
        EffectPosition current = HudscopeConfig.effectPosition(HudscopeConfig.values(), key, HudPart.byKey(block.name()));
        List<EffectPosition> values = new ArrayList<>(key.allowed());
        if (current != EffectPosition.FREE) {
            values.remove(EffectPosition.FREE);
        }
        return CycleButton.<EffectPosition>builder(ConfigTexts::choice).withValues(values).withInitialValue(current).displayOnlyValue()
                .create(0, 0, WIDGET_WIDTH, WIDGET_HEIGHT, name, (button, value) -> {
                    ConfigValues next = HudscopeConfig.values().with(key, value);
                    if (value != EffectPosition.FREE) {
                        next = next.with(block, next.get(block).attach());
                    }
                    HudscopeConfig.preview(next);
                });
    }

    /** The loaded themes by their name, "Forge" first; an id of the file that is not loaded stays selectable. */
    private CycleButton<ResourceLocation> theme(ConfigKey.ThemeId key, Component name) {
        List<ResourceLocation> ids = new ArrayList<>(ThemeManager.themes().keySet());
        ResourceLocation current = HudscopeConfig.get(key);
        if (!ids.contains(current)) {
            ids.add(current);
        }
        return CycleButton.<ResourceLocation>builder(id -> ThemeManager.themes().containsKey(id) ? ThemeManager.name(id)
                        : ConfigTexts.text("theme.unknownTheme", id.toString()).withStyle(ChatFormatting.YELLOW))
                .withValues(ids).withInitialValue(current).displayOnlyValue()
                .create(0, 0, WIDGET_WIDTH, WIDGET_HEIGHT, name, (button, value) -> set(key, value));
    }

    /** The dimensions of the world (with the three of vanilla also outside one). */
    private static Set<ResourceLocation> dimensions() {
        Set<ResourceLocation> ids = new LinkedHashSet<>(List.of(Level.OVERWORLD.location(), Level.NETHER.location(), Level.END.location()));
        ClientPacketListener connection = Minecraft.getInstance().getConnection();
        if (connection != null) {
            connection.levels().forEach(level -> ids.add(level.location()));
        }
        return ids;
    }

    private static Set<ResourceLocation> knownIds(ConfigKey.IdList key) {
        if (key == HudscopeConfig.HIDDEN_EFFECTS) {
            return BuiltInRegistries.MOB_EFFECT.keySet();
        }
        return key == HudscopeConfig.HIDDEN_LAYERS ? ClientServices.HUD.hudLayers() : Set.of();
    }

    private <T> void set(ConfigKey<T> key, T value) {
        if (key.section().equals(HudscopeConfig.THEME_SECTION)) {
            // a new default theme shows at once, also in a dimension with a theme of its own; the other theme settings show what they do
            ThemeManager.previewDefault(key == HudscopeConfig.THEME_DEFAULT);
        }
        HudscopeConfig.preview(HudscopeConfig.values().with(key, value));
        // one setting can switch others off
        children().forEach(Row::update);
    }

    abstract static class Row extends ContainerObjectSelectionList.Entry<Row> {
        private final List<AbstractWidget> widgets;

        Row(AbstractWidget... widgets) {
            this.widgets = List.of(widgets);
        }

        /** The config changed. */
        void update() {}

        @Override
        public List<? extends GuiEventListener> children() {
            return widgets;
        }

        @Override
        public List<? extends NarratableEntry> narratables() {
            return widgets;
        }
    }

    private static final class Heading extends Row {
        private final Component text;

        private Heading(Component text) {
            this.text = text;
        }

        @Override
        public void render(GuiGraphics g, int index, int top, int left, int width, int height, int mouseX, int mouseY, boolean hovering,
                float partialTick) {
            g.drawCenteredString(Minecraft.getInstance().font, text, left + width / 2, top + 8, HEADING);
        }

        @Override
        public List<? extends NarratableEntry> narratables() {
            return List.of(new NarratableEntry() {
                @Override
                public NarrationPriority narrationPriority() {
                    return NarrationPriority.HOVERED;
                }

                @Override
                public void updateNarration(NarrationElementOutput output) {
                    output.add(NarratedElementType.TITLE, text);
                }
            });
        }
    }

    private static final class Buttons extends Row {
        private static final int GAP = 4;
        private final Button leftButton;
        private final Button rightButton;

        private Buttons(Button leftButton, Button rightButton) {
            super(leftButton, rightButton);
            this.leftButton = leftButton;
            this.rightButton = rightButton;
        }

        @Override
        public void render(GuiGraphics g, int index, int top, int left, int width, int height, int mouseX, int mouseY, boolean hovering,
                float partialTick) {
            leftButton.setPosition(left, top);
            leftButton.setWidth(width - rightButton.getWidth() - GAP);
            rightButton.setPosition(left + width - rightButton.getWidth(), top);
            leftButton.render(g, mouseX, mouseY, partialTick);
            rightButton.render(g, mouseX, mouseY, partialTick);
        }
    }

    /** One button over the whole width. */
    private static final class Wide extends Row {
        private final Button button;

        private Wide(Button button) {
            super(button);
            this.button = button;
        }

        @Override
        public void render(GuiGraphics g, int index, int top, int left, int width, int height, int mouseX, int mouseY, boolean hovering,
                float partialTick) {
            button.setPosition(left, top);
            button.setWidth(width);
            button.render(g, mouseX, mouseY, partialTick);
        }
    }

    /** Name on the left, widget on the right. A list of ids has two rows: one only with the name, one only with the widget. */
    private static final class Setting extends Row {
        private final ConfigKey<?> key;
        private final Component name;
        private final AbstractWidget widget;
        private Tooltip tooltip;
        private boolean active;

        private Setting(ConfigKey<?> key, Component name, AbstractWidget widget) {
            super(widget != null ? new AbstractWidget[] {widget} : new AbstractWidget[0]);
            this.key = key;
            this.name = name;
            this.widget = widget;
            update();
        }

        @Override
        void update() {
            Component inactive = ConfigTexts.inactive(key, HudscopeConfig.values());
            active = inactive == null;
            MutableComponent text = ConfigTexts.tooltip(key, inactive);
            if (widget instanceof ThemeMapBox box) {
                note(text, "unknown", box.unknown(), ChatFormatting.YELLOW);
                note(text, "unknownThemes", box.unknownThemes(), ChatFormatting.YELLOW);
                note(text, "invalid", box.invalid(), ChatFormatting.RED);
                box.setEditable(active);
            }
            if (widget instanceof IdListBox box) {
                note(text, "unknown", box.unknown(), ChatFormatting.YELLOW);
                note(text, "invalid", box.invalid(), ChatFormatting.RED);
                box.setEditable(active);
            }
            tooltip = Tooltip.create(text);
            if (widget != null) {
                widget.active = active;
                widget.setTooltip(tooltip);
            }
        }

        private static void note(MutableComponent text, String key, List<String> ids, ChatFormatting color) {
            if (!ids.isEmpty()) {
                text.append("\n").append(ConfigTexts.text(key, String.join(", ", ids)).withStyle(color));
            }
        }

        @Override
        public void render(GuiGraphics g, int index, int top, int left, int width, int height, int mouseX, int mouseY, boolean hovering,
                float partialTick) {
            Minecraft mc = Minecraft.getInstance();
            if (name != null) {
                g.drawString(mc.font, name, left, top + (WIDGET_HEIGHT - mc.font.lineHeight) / 2 + 1, active ? TEXT : TEXT_INACTIVE);
            }
            if (widget != null) {
                widget.setPosition(name != null ? left + width - widget.getWidth() : left + 1, top);
                widget.render(g, mouseX, mouseY, partialTick);
            }
            if (hovering && mc.screen != null && (widget == null || mouseX < widget.getX())) {
                mc.screen.setTooltipForNextRenderPass(tooltip.toCharSequence(mc));
            }
        }
    }
}
