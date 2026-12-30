package com.drehverschluss.hudscope.screen;

import com.drehverschluss.hudscope.compat.coldsweat.ColdSweatSource;
import com.drehverschluss.hudscope.platform.Services;
import com.drehverschluss.hudscope.config.ConfigKey;
import com.drehverschluss.hudscope.config.ConfigSpec;
import com.drehverschluss.hudscope.config.ConfigValues;
import com.drehverschluss.hudscope.config.HudArea;
import com.drehverschluss.hudscope.config.HudscopeConfig;
import com.drehverschluss.hudscope.config.OrbEffects;
import com.drehverschluss.hudscope.config.XpStyle;
import com.drehverschluss.hudscope.hud.Hud;
import com.drehverschluss.hudscope.server.ServerLink;
import com.drehverschluss.hudscope.theme.ThemeManager;
import java.math.BigDecimal;
import java.math.RoundingMode;
import net.minecraft.ChatFormatting;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

/**
 * Names and tooltips of the settings, by the place of the key in the file. Language keys:
 * <ul>
 *     <li>{@code config.hudscope.section.<section>}</li>
 *     <li>{@code config.hudscope.<section>.<name>} and {@code ....tooltip}</li>
 *     <li>{@code config.hudscope.<section>.<name>.min}: optional, shown instead of the smallest number of a slider</li>
 *     <li>{@code config.hudscope.value.<enum class>.<constant>}</li>
 * </ul>
 * A new key without texts shows its name and its English comment of the file.
 */
final class ConfigTexts {
    private static final String PREFIX = "config.hudscope.";

    private ConfigTexts() {}

    static MutableComponent text(String key, Object... args) {
        return Component.translatable(PREFIX + key, args);
    }

    static Component section(ConfigSpec.Section section) {
        return Component.translatableWithFallback(PREFIX + "section." + section.name(), section.name());
    }

    static Component name(ConfigKey<?> key) {
        return Component.translatableWithFallback(PREFIX + key.dotted(), key.name());
    }

    /**
     * What the setting does, its default and, while it does nothing, the reason.
     *
     * @param inactive {@link #inactive}
     */
    static MutableComponent tooltip(ConfigKey<?> key, Component inactive) {
        MutableComponent tooltip = Component.translatableWithFallback(PREFIX + key.dotted() + ".tooltip", String.join(" ", key.comment()));
        Component standard = defaultValue(key);
        if (standard != null) {
            tooltip.append("\n").append(text("default", standard).withStyle(ChatFormatting.GRAY));
        }
        if (inactive != null) {
            tooltip.append("\n").append(inactive.copy().withStyle(ChatFormatting.YELLOW));
        }
        return tooltip;
    }

    private static Component defaultValue(ConfigKey<?> key) {
        return switch (key) {
            case ConfigKey.Bool k -> k.defaultValue() ? CommonComponents.OPTION_ON : CommonComponents.OPTION_OFF;
            case ConfigKey.Choice<?> k -> choice(k.defaultValue());
            case ConfigKey.Int k -> number(k, k.slider(), k.defaultValue());
            case ConfigKey.Num k -> number(k, k.slider(), k.defaultValue());
            case ConfigKey.ThemeId k -> ThemeManager.name(k.defaultValue());
            case ConfigKey.ThemeMap k -> Component.literal(String.join(", ", k.defaultValue().entrySet().stream().map(e -> e.getKey() + " = " + e.getValue()).toList()));
            default -> null;
        };
    }

    static Component choice(Enum<?> value) {
        return Component.translatableWithFallback(PREFIX + "value." + value.getDeclaringClass().getSimpleName() + "." + value.name(), value.name());
    }

    static Component number(ConfigKey<?> key, ConfigKey.Slider slider, double value) {
        String min = PREFIX + key.dotted() + ".min";
        if (value <= slider.min() && I18n.exists(min)) {
            return Component.translatable(min);
        }
        BigDecimal shown = BigDecimal.valueOf(slider.percent() ? value * 100 : value).setScale(2, RoundingMode.HALF_UP).stripTrailingZeros();
        return Component.literal(shown.toPlainString() + (slider.percent() ? " %" : ""));
    }

    /** Why the setting does nothing right now, null: it works. */
    static Component inactive(ConfigKey<?> key, ConfigValues values) {
        if (key == HudscopeConfig.ENABLED) {
            return null;
        }
        if (HudscopeConfig.fixed(key)) {
            HudArea area = HudArea.of(key);
            // the places of the effects are in the layout editor, the theme is not
            return ServerLink.operator() && area == HudArea.THEME ? ServerLink.locked(area).append(" ").append(Component.translatable("hudscope.locked.theme.operator"))
                    : ServerLink.locked(area);
        }
        if (!values.get(HudscopeConfig.ENABLED)) {
            return text("inactive.hud");
        }
        boolean divider = key == HudscopeConfig.XP_DIVIDER;
        if ((divider || key == HudscopeConfig.XP_MEDALLION) && values.get(HudscopeConfig.XP_STYLE) != XpStyle.MEDALLION) {
            return text("inactive.medallion", name(HudscopeConfig.XP_STYLE), choice(XpStyle.MEDALLION));
        }
        if ((divider || key.section().equals(HudscopeConfig.SKILLS_SECTION) && key != HudscopeConfig.SKILL_BOOK) && !Hud.skillRow()) {
            return text("inactive.skills");
        }
        if ((key == HudscopeConfig.KEY_MODE || key == HudscopeConfig.ONE_SPELL) && !values.get(HudscopeConfig.SKILL_BOOK)) {
            return text("inactive.skillBook", name(HudscopeConfig.SKILL_BOOK));
        }
        if (key == HudscopeConfig.THEME_DIMENSIONS && !values.get(HudscopeConfig.THEME_BY_DIMENSION)) {
            return text("inactive.byDimension", name(HudscopeConfig.THEME_BY_DIMENSION));
        }
        if (key.section().equals(HudscopeConfig.TEMPERATURE_SECTION)) {
            if (!Services.PLATFORM.isModLoaded(ColdSweatSource.MOD_ID)) {
                return text("inactive.coldsweat");
            }
            if (key != HudscopeConfig.TEMPERATURE_ENABLED && !values.get(HudscopeConfig.TEMPERATURE_ENABLED)) {
                return text("inactive.temperature", name(HudscopeConfig.TEMPERATURE_ENABLED));
            }
            if (key == HudscopeConfig.TEMPERATURE_BELT_EFFECTS && values.get(HudscopeConfig.TEMPERATURE_ORB_EFFECTS) == OrbEffects.OFF) {
                return text("inactive.orbEffects", name(HudscopeConfig.TEMPERATURE_ORB_EFFECTS), choice(OrbEffects.OFF));
            }
        }
        return null;
    }
}
