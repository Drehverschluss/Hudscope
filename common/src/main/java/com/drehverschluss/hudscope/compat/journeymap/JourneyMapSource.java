package com.drehverschluss.hudscope.compat.journeymap;

import com.drehverschluss.hudscope.compat.MinimapSource;
import com.drehverschluss.hudscope.compat.ModLink;
import java.lang.reflect.Field;
import java.lang.reflect.Method;

/** Where the minimap of JourneyMap is (tested with 6.0.10), read by reflection. */
public final class JourneyMapSource implements MinimapSource {
    public static final String MOD_ID = "journeymap";

    private final ModLink link = new ModLink("JourneyMap", "effects in the corner of the screen can be below the minimap");
    private MinimapSource map;

    @Override
    public Area read() {
        return link.get(() -> {
            if (map == null) {
                map = new Access();
            }
            return map.read();
        }, null);
    }

    private static final class Access implements MinimapSource {
        private final Object manager;
        private final Method enabled;
        private final Method miniMap;
        private final Method displayVars;
        private final Field x;
        private final Field y;
        private final Field width;
        private final Field height;

        Access() {
            try {
                Class<?> type = Class.forName("journeymap.client.ui.UIManager");
                manager = type.getField("INSTANCE").get(null);
                enabled = type.getMethod("isMiniMapEnabled");
                miniMap = type.getMethod("getMiniMap");
                displayVars = miniMap.getReturnType().getMethod("getDisplayVars");
                Class<?> vars = displayVars.getReturnType();
                x = vars.getField("textureX");
                y = vars.getField("textureY");
                width = vars.getField("minimapWidth");
                height = vars.getField("minimapHeight");
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(e);
            }
        }

        @Override
        public Area read() {
            try {
                if (!(boolean) enabled.invoke(manager)) {
                    return null;
                }
                // null until the map was drawn once
                Object vars = displayVars.invoke(miniMap.invoke(manager));
                return vars == null ? null : new Area(x.getInt(vars), y.getInt(vars), width.getInt(vars), height.getInt(vars));
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(e);
            }
        }
    }
}
