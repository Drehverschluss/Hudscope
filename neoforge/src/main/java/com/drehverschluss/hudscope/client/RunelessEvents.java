package com.drehverschluss.hudscope.client;

import com.drehverschluss.runelessrpg.api.ManaInsufficientEvent;
import net.neoforged.neoforge.common.NeoForge;

/** The client event of RunelessRPG. Only loaded if RunelessRPG is installed. */
public final class RunelessEvents {
    private RunelessEvents() {}

    public static void onManaInsufficient(Runnable listener) {
        NeoForge.EVENT_BUS.addListener(ManaInsufficientEvent.class, event -> listener.run());
    }
}
