package com.drehverschluss.hudscope.compat;

import com.drehverschluss.hudscope.Constants;
import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.function.Supplier;

/**
 * The connection to one optional mod. All code that touches classes of the mod runs through {@link #get} or {@link #run}: the
 * first exception or missing class switches the integration off until the game is restarted (one warning with the stack trace
 * in the log and one chat line), afterwards the HUD looks as without the mod. The calling class must not have types of the mod itself.
 */
public final class ModLink {
    /** Mods whose integration failed and that the player was not told about yet. */
    private static final Queue<String> UNREPORTED = new ConcurrentLinkedQueue<>();

    private final String mod;
    private final String consequence;
    private volatile boolean works = true;

    /** @param consequence what the player sees after an error, for the log */
    public ModLink(String mod, String consequence) {
        this.mod = mod;
        this.consequence = consequence;
    }

    /** No error so far. */
    public boolean works() {
        return works;
    }

    /** Runs the code; {@code otherwise} if it fails now or failed before. */
    public <T> T get(Supplier<T> code, T otherwise) {
        if (!works) {
            return otherwise;
        }
        try {
            return code.get();
        } catch (RuntimeException | LinkageError e) {
            fail(e);
            return otherwise;
        }
    }

    public void run(Runnable code) {
        get(() -> {
            code.run();
            return null;
        }, null);
    }

    /** Name of the next mod whose integration failed, for the chat; null: none. */
    static String nextFailed() {
        return UNREPORTED.poll();
    }

    private void fail(Throwable error) {
        works = false;
        UNREPORTED.add(mod);
        Constants.LOG.warn("Hudscope: the {} integration failed and is off until the game is restarted: {}", mod, consequence, error);
    }
}
