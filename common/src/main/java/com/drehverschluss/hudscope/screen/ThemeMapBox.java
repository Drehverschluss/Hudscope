package com.drehverschluss.hudscope.screen;

import com.mojang.blaze3d.platform.InputConstants;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;

/**
 * Text field for pairs {@code dimension = theme}, separated by commas. A dimension or theme the game does not know is yellow but kept
 * (a resource pack or a mod may be missing only today), text that is no pair of ids is red and not saved. At the end of the text the rest
 * of a known dimension (left of "=") or theme (right of it) is suggested in grey, Tab takes it.
 */
final class ThemeMapBox extends EditBox {
    private static final int MAX_LENGTH = 10_000;
    private static final Pattern ENTRY = Pattern.compile("[^,]+");
    private static final Style UNKNOWN = Style.EMPTY.withColor(ChatFormatting.YELLOW);
    private static final Style INVALID = Style.EMPTY.withColor(ChatFormatting.RED);

    private final Font font;
    private final Set<ResourceLocation> dimensions;
    private final Set<ResourceLocation> themes;
    private final List<String> unknown = new ArrayList<>();
    private final List<String> unknownThemes = new ArrayList<>();
    private final List<String> invalid = new ArrayList<>();
    private Style[] styles = {};
    private String suggestion;

    ThemeMapBox(Font font, int width, int height, Component name, Map<ResourceLocation, ResourceLocation> pairs, Set<ResourceLocation> dimensions,
            Set<ResourceLocation> themes, Consumer<Map<ResourceLocation, ResourceLocation>> changed) {
        super(font, 0, 0, width, height, name);
        this.font = font;
        this.dimensions = dimensions;
        this.themes = themes;
        setMaxLength(MAX_LENGTH);
        setFormatter(this::format);
        setValue(String.join(", ", pairs.entrySet().stream().map(e -> e.getKey() + " = " + e.getValue()).toList()));
        moveCursorToStart(false);
        read(getValue());
        setResponder(text -> changed.accept(read(text)));
    }

    /** Dimensions the game does not know. */
    List<String> unknown() {
        return unknown;
    }

    /** Themes that are not loaded. */
    List<String> unknownThemes() {
        return unknownThemes;
    }

    List<String> invalid() {
        return invalid;
    }

    private Map<ResourceLocation, ResourceLocation> read(String text) {
        Map<ResourceLocation, ResourceLocation> pairs = new LinkedHashMap<>();
        unknown.clear();
        unknownThemes.clear();
        invalid.clear();
        styles = new Style[text.length()];
        Arrays.fill(styles, Style.EMPTY);
        String last = "";
        Matcher entries = ENTRY.matcher(text);
        while (entries.find()) {
            String entry = entries.group();
            if (entry.isBlank()) {
                continue;
            }
            int equals = entry.indexOf('=');
            String left = (equals < 0 ? entry : entry.substring(0, equals)).trim();
            String right = equals < 0 ? "" : entry.substring(equals + 1).trim();
            ResourceLocation dimension = ResourceLocation.tryParse(left);
            ResourceLocation theme = right.isEmpty() ? null : ResourceLocation.tryParse(right);
            int start = entries.start();
            if (dimension == null || theme == null) {
                invalid.add(entry.trim());
                Arrays.fill(styles, start, entries.end(), INVALID);
            } else {
                pairs.put(dimension, theme);
                if (!dimensions.isEmpty() && !dimensions.contains(dimension)) {
                    unknown.add(left);
                    Arrays.fill(styles, start, start + equals, UNKNOWN);
                }
                if (!themes.contains(theme)) {
                    unknownThemes.add(right);
                    Arrays.fill(styles, start + equals + 1, entries.end(), UNKNOWN);
                }
            }
            last = entries.end() == text.length() ? entry : "";
        }
        suggest(last);
        return pairs;
    }

    /** The first known dimension (left of "=") or theme (right of it) that starts with what is typed at the end of the text. */
    private void suggest(String entry) {
        int equals = entry.indexOf('=');
        String start = (equals < 0 ? entry : entry.substring(equals + 1)).stripLeading();
        Set<ResourceLocation> known = equals < 0 ? dimensions : themes;
        suggestion = start.isEmpty() || start.endsWith(" ") ? null : known.stream()
                .map(id -> id.getNamespace().equals(ResourceLocation.DEFAULT_NAMESPACE) && id.getPath().startsWith(start) ? id.getPath() : id.toString())
                .filter(id -> id.startsWith(start) && id.length() > start.length())
                .min(String::compareTo).map(id -> id.substring(start.length())).orElse(null);
        int room = getInnerWidth() - font.width(getValue());
        setSuggestion(suggestion != null && room > 0 ? font.plainSubstrByWidth(suggestion, room) : null);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == InputConstants.KEY_TAB && modifiers == 0 && suggestion != null && canConsumeInput()
                && getCursorPosition() == getValue().length()) {
            insertText(suggestion);
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    /** @param offset place of the part in the whole text */
    private FormattedCharSequence format(String part, int offset) {
        List<FormattedCharSequence> runs = new ArrayList<>();
        int start = 0;
        for (int i = 1; i <= part.length(); i++) {
            if (i == part.length() || style(offset + i) != style(offset + start)) {
                runs.add(FormattedCharSequence.forward(part.substring(start, i), style(offset + start)));
                start = i;
            }
        }
        return FormattedCharSequence.composite(runs);
    }

    private Style style(int index) {
        return index < styles.length ? styles[index] : Style.EMPTY;
    }
}
