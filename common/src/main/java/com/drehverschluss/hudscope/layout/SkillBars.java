package com.drehverschluss.hudscope.layout;

import com.drehverschluss.hudscope.config.HudscopeConfig;
import com.drehverschluss.hudscope.hud.Layout;
import com.drehverschluss.hudscope.state.HudState;
import com.drehverschluss.hudscope.state.StateCollector;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.chat.Component;

/**
 * Where the skill bars 2 and 3 stand at their default place: one above the other on the belt, right above its skill row. A bar takes a row
 * there ({@link #onBelt}) only while it is shown, lies across and was neither moved nor detached. The cast bar with everything attached to it
 * then stands above these rows, and so do the item name and the messages. Moved, detached or upright bars make no room anywhere.
 * <p>
 * Bars that are not shown stand above the cast bar line at their default place, so the layout editor can draw them faded without covering
 * what is there. The same goes for both of them with the flat belt: it has no skill row, so the game shows no bars either.
 */
public final class SkillBars {
    public static final List<HudPart> BARS = List.of(HudPart.SKILL_BAR_2, HudPart.SKILL_BAR_3);
    /** From the top of the rows on the belt to the row of a bar that is not shown: over the cast bar and the items beside it. */
    private static final int ABOVE_CAST_LINE = Layout.RESOURCE_BOTTOM_UP - Layout.BELT_HEIGHT + Layout.RESOURCE_ICON + 2;

    private SkillBars() {}

    /** There are bars 2 and 3 at all: not with {@code skills.skillBook = false}. */
    public static boolean available() {
        return HudscopeConfig.skillBook();
    }

    /** Name of the state of a bar: automatic, on or off. */
    public static Component visibility(Placement p) {
        return Component.translatable("hudscope.bar." + (p.auto() ? "auto" : p.hidden() ? "off" : "on"));
    }

    /** The number of the bar: 2 or 3. */
    public static int number(HudPart bar) {
        return bar == HudPart.SKILL_BAR_2 ? 2 : 3;
    }

    /** The bar is attached to the belt, lies across and was not moved. */
    public static boolean atHome(HudPart bar) {
        Placement p = HudLayout.placement(bar);
        return p.attached() && p.x() == 0 && p.y() == 0 && !p.vertical();
    }

    /** Something is in the bar that is at this place now, a spell or a function of the controls screen. */
    static boolean filled(HudPart bar) {
        HudState state = StateCollector.latest();
        return state != null && !state.skills().bar(number(bar)).isEmpty();
    }

    /** The game draws the bar: it is switched on, or automatic with something in it, and the belt has a skill row. */
    public static boolean shown(HudPart bar, boolean skillRow) {
        return skillRow && HudLayout.shown(bar);
    }

    /** The bar takes a row on the belt. */
    public static boolean onBelt(HudPart bar, boolean skillRow) {
        return shown(bar, skillRow) && atHome(bar);
    }

    /**
     * The bars below a part that stands on their rows.
     *
     * @param part a skill bar (at its default place, wherever it is now), or the cast bar
     */
    static List<HudPart> below(HudPart part, boolean skillRow) {
        List<HudPart> below = new ArrayList<>(BARS.size());
        boolean pale = part.skillBar() && !shown(part, skillRow);
        for (HudPart bar : BARS) {
            if (bar != part && onBelt(bar, skillRow) && (!part.skillBar() || pale || bar.compareTo(part) < 0)) {
                below.add(bar);
            }
        }
        if (pale) {
            for (HudPart bar : BARS) {
                if (bar.compareTo(part) < 0 && !shown(bar, skillRow) && atHome(bar)) {
                    below.add(bar);
                }
            }
        }
        return below;
    }

    /** How far the cast bar line stands above its usual place on the belt, without sizes; 0: no bar below it, or the cast bar is detached. */
    public static int castBarRaise(boolean skillRow) {
        return HudLayout.placement(HudPart.CAST_BAR).attached() ? raise(HudPart.CAST_BAR, skillRow) : 0;
    }

    /** How far a bar at its default place, or the cast bar, stands above the place it has without other bars. Without sizes. */
    static int raise(HudPart part, boolean skillRow) {
        int rows = below(part, skillRow).size() * Layout.SKILL_BAR_PITCH;
        return part.skillBar() && !shown(part, skillRow) ? rows + ABOVE_CAST_LINE : rows;
    }
}
