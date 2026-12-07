package com.drehverschluss.hudscope.screen;

import com.mojang.blaze3d.platform.InputConstants;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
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
 * Text field for a list of ids, separated by commas. Ids the game does not know are yellow but kept (their mod may be missing only
 * today), text that is no id is red and not saved. The rest of a known id is suggested in grey, Tab takes it.
 */
final class IdListBox extends EditBox {
    private static final int MAX_LENGTH = 10_000;
    private static final Pattern ENTRY = Pattern.compile("[^,\\s]+");
    private static final Style UNKNOWN = Style.EMPTY.withColor(ChatFormatting.YELLOW);
    private static final Style INVALID = Style.EMPTY.withColor(ChatFormatting.RED);

    private final Font font;
    /** Empty: not known yet, nothing is marked. */
    private final Set<ResourceLocation> known;
    private final List<String> unknown = new ArrayList<>();
    private final List<String> invalid = new ArrayList<>();
    private Style[] styles = {};
    private String suggestion;

    IdListBox(Font font, int width, int height, Component name, List<ResourceLocation> ids, Set<ResourceLocation> known,
            Consumer<List<ResourceLocation>> changed) {
        super(font, 0, 0, width, height, name);
        this.font = font;
        this.known = known;
        setMaxLength(MAX_LENGTH);
        setFormatter(this::format);
        setValue(String.join(", ", ids.stream().map(ResourceLocation::toString).toList()));
        moveCursorToStart(false);
        read(getValue());
        setResponder(text -> changed.accept(read(text)));
    }

    List<String> unknown() {
        return unknown;
    }

    List<String> invalid() {
        return invalid;
    }

    private List<ResourceLocation> read(String text) {
        Set<ResourceLocation> ids = new LinkedHashSet<>();
        unknown.clear();
        invalid.clear();
        styles = new Style[text.length()];
        Arrays.fill(styles, Style.EMPTY);
        String last = "";
        Matcher entries = ENTRY.matcher(text);
        while (entries.find()) {
            String entry = entries.group();
            ResourceLocation id = ResourceLocation.tryParse(entry);
            if (id == null) {
                invalid.add(entry);
                Arrays.fill(styles, entries.start(), entries.end(), INVALID);
            } else {
                ids.add(id);
                if (!known.isEmpty() && !known.contains(id)) {
                    unknown.add(entry);
                    Arrays.fill(styles, entries.start(), entries.end(), UNKNOWN);
                }
            }
            last = entries.end() == text.length() ? entry : "";
        }
        suggest(last);
        return List.copyOf(ids);
    }

    /** The first known id that starts with the entry at the end of the text. Vanilla ids also without their namespace. */
    private void suggest(String start) {
        suggestion = start.isEmpty() ? null : known.stream()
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
