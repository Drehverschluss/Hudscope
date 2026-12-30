package com.drehverschluss.hudscope.screen;

import com.drehverschluss.hudscope.HudscopeClient;
import com.drehverschluss.hudscope.config.ClassResourcesConfig;
import com.drehverschluss.hudscope.config.ConfigValues;
import com.drehverschluss.hudscope.config.HudArea;
import com.drehverschluss.hudscope.config.HudscopeConfig;
import com.drehverschluss.hudscope.config.ServerRules;
import com.drehverschluss.hudscope.hud.Hud;
import com.drehverschluss.hudscope.hud.HudScale;
import com.drehverschluss.hudscope.hud.Layout;
import com.drehverschluss.hudscope.server.ServerLink;
import com.drehverschluss.hudscope.state.SampleEffects;
import com.drehverschluss.hudscope.theme.ThemeManager;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.components.toasts.SystemToast;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

/**
 * All settings of {@code client.json}. Every change is in effect at once ({@link HudscopeConfig#preview}) and is written when the screen
 * closes, however that happens; "Cancel" puts the old values back first.
 * <p>
 * In a world the settings are a panel between the two columns of effects and above the belt, without blur or darkening around it, so the
 * real HUD is the preview. In the main menu the panel has the height of the screen.
 */
public final class ConfigScreen extends Screen {
    private static final SystemToast.SystemToastId TOAST = new SystemToast.SystemToastId();

    /** The effects above the orbs begin 158 px from the middle. */
    private static final int PANEL_WIDTH = 310;
    private static final int PANEL_COLOR = 0xF0101010;
    private static final int TOP = 2;
    private static final int PAD = 3;
    private static final int BUTTON_HEIGHT = 20;
    private static final int TITLE_HEIGHT = 13;
    private static final int RELOAD_WIDTH = 90;
    /** Free below the panel if the window is high enough, in HUD pixels: belt, cast bar, class resources and item name. */
    private static final int FREE_UP = 112;
    /** Always free: the belt. */
    private static final int BELT_UP = Layout.BELT_HEIGHT + 2;
    /** The panel leaves more than the belt free only if it still reaches down to here. */
    private static final int WANTED_BOTTOM = 220;

    private final Screen parent;
    /** What "Cancel" goes back to: the settings of the file when it was read last. */
    private HudscopeConfig.Snapshot before;
    private int loads;
    /** What the server set when the widgets were made. */
    private ServerRules rules;
    private ConfigList list;
    private double scroll;
    private int left;
    private int bottom;
    private boolean panelHidden;
    private Button defaults;
    private boolean askDefaults;

    /** Reads the files first, so changes made by hand are shown and not overwritten. */
    public ConfigScreen(Screen parent) {
        super(ConfigTexts.text("title"));
        this.parent = parent;
        List<Component> lines = HudscopeClient.reloadCommand();
        // the last line only says that the files were read
        lines.subList(0, lines.size() - 1).forEach(ConfigScreen::toast);
        onLoaded();
    }

    private void onLoaded() {
        before = HudscopeConfig.snapshot();
        loads = HudscopeConfig.loads();
    }

    private boolean inWorld() {
        return minecraft.level != null;
    }

    @Override
    protected void init() {
        boolean world = inWorld();
        boolean editor = ServerLink.editorOpen();
        rules = HudscopeConfig.rules();
        HudScale scale = HudScale.current();
        left = (width - PANEL_WIDTH) / 2;
        bottom = world ? Math.max(height - scale.toGui(FREE_UP), Math.min(height - scale.toGui(BELT_UP), WANTED_BOTTOM)) : height - TOP;
        int x = left + PAD;
        int inner = PANEL_WIDTH - 2 * PAD;
        int y = TOP + TITLE_HEIGHT;
        if (world) {
            int half = (inner - PAD) / 2;
            addRenderableWidget(CycleButton.onOffBuilder(SampleEffects.on()).withTooltip(on -> Tooltip.create(ConfigTexts.text("samples.tooltip")))
                    .create(x, y, half, BUTTON_HEIGHT, ConfigTexts.text("samples"), (button, on) -> SampleEffects.set(on)));
            addRenderableWidget(Button.builder(ConfigTexts.text("hide"), button -> panelHidden = true)
                    .tooltip(Tooltip.create(ConfigTexts.text("hide.tooltip"))).bounds(x + inner - half, y, half, BUTTON_HEIGHT).build());
            y += BUTTON_HEIGHT + PAD;
        } else {
            y += TITLE_HEIGHT;
        }
        int buttons = bottom - PAD - BUTTON_HEIGHT;
        Button layout = Button.builder(ConfigTexts.text("layout"), button -> minecraft.setScreen(new LayoutEditorScreen(this)))
                .tooltip(Tooltip.create(!editor ? ServerLink.editorLocked() : ConfigTexts.text(world ? "layout.tooltip" : "layout.no_world"))).build();
        layout.active = world && editor && Hud.isActive();
        list = new ConfigList(minecraft, left, y, PANEL_WIDTH, buttons - PAD - y, layout);
        list.addButtons(ConfigTexts.text("section.files"),
                Button.builder(ConfigTexts.text("open"), button -> Util.getPlatform().openPath(ClassResourcesConfig.path()))
                        .tooltip(Tooltip.create(ConfigTexts.text("open.tooltip"))).build(),
                Button.builder(ConfigTexts.text("reload"), button -> reload())
                        .tooltip(Tooltip.create(ConfigTexts.text("reload.tooltip"))).width(RELOAD_WIDTH).build());
        list.setScrollAmount(scroll);
        addRenderableWidget(list);

        int third = (inner - 2 * PAD) / 3;
        askDefaults = false;
        defaults = addRenderableWidget(Button.builder(ConfigTexts.text("defaults"), button -> defaults())
                .tooltip(Tooltip.create(ConfigTexts.text("defaults.tooltip"))).bounds(x, buttons, third, BUTTON_HEIGHT).build());
        addRenderableWidget(Button.builder(CommonComponents.GUI_CANCEL, button -> cancel())
                .tooltip(Tooltip.create(ConfigTexts.text("cancel.tooltip"))).bounds(x + third + PAD, buttons, third, BUTTON_HEIGHT).build());
        addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, button -> onClose())
                .bounds(x + inner - third, buttons, third, BUTTON_HEIGHT).build());
    }

    // ------------------------------------------------------------------------------------------------ buttons

    /** The first click asks, the second one does it. */
    private void defaults() {
        if (askDefaults) {
            HudscopeConfig.preview(ConfigValues.defaults(HudscopeConfig.SPEC));
            ThemeManager.previewDefault(false);
            rebuild();
        } else {
            askDefaults(true);
        }
    }

    private void askDefaults(boolean ask) {
        askDefaults = ask;
        defaults.setMessage(ask ? ConfigTexts.text("defaults.ask").withStyle(ChatFormatting.YELLOW) : ConfigTexts.text("defaults"));
    }

    private void cancel() {
        HudscopeConfig.restore(before);
        onClose();
    }

    /** Like {@code /hudscope reload}. Changes that are not saved yet are lost. */
    private void reload() {
        HudscopeClient.reloadCommand().forEach(ConfigScreen::toast);
        onLoaded();
        rebuild();
    }

    private static void toast(Component message) {
        Minecraft mc = Minecraft.getInstance();
        mc.getToasts().addToast(SystemToast.multiline(mc, TOAST, ConfigTexts.text("title"), message));
    }

    /** New widgets with the values in effect. */
    private void rebuild() {
        scroll = list.getScrollAmount();
        rebuildWidgets();
    }

    /** The layout editor or the skill book opened from here saved a layout: "Cancel" keeps it (it puts back only what was changed here). */
    public void keepLayout() {
        ConfigValues now = HudscopeConfig.own();
        before = new HudscopeConfig.Snapshot(before.own().take(now, HudArea.LAYOUT.keys()).take(now, HudArea.DISPLAYS.keys()), null);
    }

    // ------------------------------------------------------------------------------------------------ screen

    @Override
    public void tick() {
        // something else read the files, for example F3+T
        if (loads != HudscopeConfig.loads()) {
            onLoaded();
            rebuild();
        } else if (!rules.equals(HudscopeConfig.rules())) {
            // the server sets something else now
            rebuild();
        }
    }

    @Override
    protected void repositionElements() {
        rebuild();
    }

    @Override
    public void removed() {
        SampleEffects.set(false);
        ThemeManager.previewDefault(false);
        if (!HudscopeConfig.save()) {
            toast(ConfigTexts.text("not_saved", HudscopeConfig.SPEC.displayPath()));
        }
    }

    @Override
    public void onClose() {
        minecraft.setScreen(parent);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (panelHidden) {
            panelHidden = false;
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (panelHidden) {
            panelHidden = false;
            return true;
        }
        if (askDefaults && !defaults.isMouseOver(mouseX, mouseY)) {
            askDefaults(false);
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        if (panelHidden) {
            g.drawCenteredString(font, ConfigTexts.text("hidden"), width / 2, TOP + PAD, 0xFFFFFFFF);
            return;
        }
        super.render(g, mouseX, mouseY, partialTick);
        g.drawCenteredString(font, title, width / 2, TOP + PAD, 0xFFFFFFFF);
        if (!inWorld()) {
            g.drawCenteredString(font, ConfigTexts.text("no_preview").withStyle(ChatFormatting.GRAY), width / 2, TOP + TITLE_HEIGHT + 1, 0xFFFFFFFF);
        }
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        if (inWorld()) {
            g.fill(left, TOP, left + PANEL_WIDTH, bottom, PANEL_COLOR);
        } else {
            super.renderBackground(g, mouseX, mouseY, partialTick);
        }
    }
}
