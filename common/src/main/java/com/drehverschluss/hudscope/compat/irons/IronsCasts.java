package com.drehverschluss.hudscope.compat.irons;

import com.drehverschluss.hudscope.config.SkillsConfig;
import com.drehverschluss.hudscope.input.HeldSpell;
import com.drehverschluss.hudscope.skill.SpellKey;
import io.redspace.ironsspellbooks.api.magic.SpellSelectionManager;
import io.redspace.ironsspellbooks.api.spells.AbstractSpell;
import io.redspace.ironsspellbooks.api.spells.CastType;
import io.redspace.ironsspellbooks.network.casting.CancelCastPacket;
import io.redspace.ironsspellbooks.network.casting.QuickCastPacket;
import io.redspace.ironsspellbooks.player.ClientMagicData;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * Casts spells of Iron's Spells (tested with 3.16.4) the way its own quick cast keys do: with the number of the spell in its list, which
 * changes with the equipment and is looked up for every cast. The cast runs on the server; a continuous one goes on until the same number
 * comes again or it is cancelled, so letting go of the key cancels it, unless the player wants to press only once
 * ({@link SkillsConfig#pressOnce}).
 */
final class IronsCasts {
    /** So long a cast that was sent counts as running before the server has answered; it does not answer if there is not enough mana. */
    private static final int WAIT_TICKS = 10;
    /** So long a continuous spell that was let go early is still cancelled as soon as it starts. */
    private static final int LATE_TICKS = 40;

    /** A cast with a cast time was sent, and the server has not answered yet: ticks left to wait. */
    private int waiting;
    /** A continuous spell that was let go before the server had started it; null: none. */
    private ResourceLocation late;
    private int lateTicks;

    boolean casting() {
        return ClientMagicData.isCasting() || waiting > 0;
    }

    void tick() {
        waiting = ClientMagicData.isCasting() ? 0 : Math.max(0, waiting - 1);
        if (late != null) {
            if (casts(late)) {
                send(new CancelCastPacket(true));
                late = null;
            } else if (--lateTicks <= 0) {
                late = null;
            }
        }
    }

    HeldSpell press(ResourceLocation spell) {
        SpellSelectionManager manager = ClientMagicData.getSpellSelectionManager();
        int number = manager != null ? number(manager, spell) : -1;
        if (number < 0) {
            return null;
        }
        CastType type = manager.getAllSpells().get(number).spellData.getSpell().getCastType();
        boolean hold = type == CastType.CONTINUOUS && !SkillsConfig.pressOnce(new SpellKey(IronsSource.MOD_ID, spell));
        return new Cast(spell, number, type, hold);
    }

    private static int number(SpellSelectionManager manager, ResourceLocation spell) {
        List<SpellSelectionManager.SelectionOption> options = manager.getAllSpells();
        String name = spell.toString();
        for (int i = 0; i < options.size(); i++) {
            AbstractSpell candidate = options.get(i).spellData.getSpell();
            try {
                if (name.equals(candidate.getSpellId())) {
                    return i;
                }
            } catch (RuntimeException e) {
                // a broken spell of an addon; IronsSpells left it out and logged it
            }
        }
        return -1;
    }

    private static boolean casts(ResourceLocation spell) {
        return ClientMagicData.isCasting() && spell.toString().equals(ClientMagicData.getCastingSpellId());
    }

    private static void send(CustomPacketPayload payload) {
        ClientPacketListener connection = Minecraft.getInstance().getConnection();
        if (connection != null) {
            connection.send(new ServerboundCustomPayloadPacket(payload));
        }
    }

    private final class Cast implements HeldSpell {
        private final ResourceLocation spell;
        private final int number;
        private final CastType type;
        /** Continuous, and it ends when the key is let go. */
        private final boolean hold;
        private boolean sent;
        /** The server started it, and it has not ended. */
        private boolean running;
        private boolean ran;

        private Cast(ResourceLocation spell, int number, CastType type, boolean hold) {
            this.spell = spell;
            this.number = number;
            this.type = type;
            this.hold = hold;
        }

        @Override
        public boolean tick() {
            if (!sent) {
                sent = true;
                late = null;
                // the same spell runs already (Iron's own key, or pressed once): the packet ends it
                running = casts(spell);
                if (!running && type != CastType.INSTANT) {
                    waiting = WAIT_TICKS;
                }
                send(new QuickCastPacket(number));
                ran = running;
                return !(running && hold);
            }
            boolean now = casts(spell);
            if (running && !now) {
                running = false;
                return false;
            }
            running = now;
            ran |= now;
            // the book or the weapon is gone; Iron's would go on casting
            return !hold || number(ClientMagicData.getSpellSelectionManager(), spell) >= 0;
        }

        @Override
        public void stop() {
            if (!hold || !sent) {
                return;
            }
            if (casts(spell)) {
                send(new CancelCastPacket(true));
            } else if (!ran) {
                late = spell;
                lateTicks = LATE_TICKS;
            }
        }
    }
}
