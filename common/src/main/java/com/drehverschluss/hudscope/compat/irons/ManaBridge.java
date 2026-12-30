package com.drehverschluss.hudscope.compat.irons;

import com.drehverschluss.hudscope.compat.ModLink;
import java.lang.reflect.Method;

/**
 * The RunelessRPG Mana Bridge (tested with 0.2.0): with it RunelessRPG and Iron's Spells share one mana, so the right orb also stands for the
 * mana bar of Iron's Spells. Read by reflection, there is no compile dependency.
 */
public final class ManaBridge {
    public static final String MOD_ID = "runelessrpg_bridge";

    private final ModLink link = new ModLink("RunelessRPG Mana Bridge", "Iron's Spells shows its own mana bar next to the orb");
    private Method adapter;
    private Method connected;

    /** Only call this if the Mana Bridge is installed. */
    public ManaBridge() {
        link.run(() -> {
            try {
                adapter = Class.forName("com.drehverschluss.runelessrpg_bridge.core.Adapters").getMethod("getOrNull", String.class);
                connected = Class.forName("com.drehverschluss.runelessrpg_bridge.api.AdapterStatus").getMethod("isConnected");
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(e);
            }
        });
    }

    /** Iron's Spells uses the shared mana on this server: the bridge is there too and nothing keeps it from connecting Iron's Spells. */
    public boolean shared() {
        return link.get(() -> {
            try {
                Object irons = adapter.invoke(null, IronsSource.MOD_ID);
                return irons != null && (boolean) connected.invoke(irons);
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(e);
            }
        }, false);
    }
}
