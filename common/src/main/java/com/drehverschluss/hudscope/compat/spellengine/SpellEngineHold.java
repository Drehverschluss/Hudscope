package com.drehverschluss.hudscope.compat.spellengine;

import com.drehverschluss.hudscope.input.HeldSpell;
import com.drehverschluss.hudscope.input.KeyStates;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.spell_engine.client.casting.ClientCastController;
import net.spell_engine.client.gui.HudMessages;
import net.spell_engine.client.input.SpellHotbar;
import net.spell_engine.internals.casting.SpellCast;
import net.spell_engine.internals.casting.SpellCaster;
import net.spell_engine.network.Packets;

/**
 * Casts a spell of Spell Engine (tested with 1.10.9) while a key of Hudscope is held. There are two ways:
 * <ul>
 *     <li>Spell Engine has a key for the spell: that one is held. Spell Engine then does everything itself (hold or press, charge, channel).
 *     The key is looked up by the spell: the first one is usually on the use key, and a staff with a spell moves all others.</li>
 *     <li>It has none (more than nine spells, unbound and not deferred), or its keys go to the hotbar right now: the spell goes straight to its
 *     cast controller. That alone would not do, because Spell Engine ends the spell of a key it has that is not down.</li>
 * </ul>
 */
final class SpellEngineHold implements HeldSpell {
    /** What the held key did last, so holding it on does not start or stop the spell again and again. */
    private enum Did { NOTHING, START, STOP }

    private final ResourceLocation spell;
    private final KeyMapping pressed;
    /** The player who holds it. After death and in another dimension there is a new one, whose cast controller knows nothing of the spell. */
    private LocalPlayer caster;
    /** The key of Spell Engine that is held; null: none. */
    private KeyMapping target;
    private boolean direct;
    private Did did = Did.NOTHING;
    private boolean told;

    /** @param pressed the key of Hudscope */
    SpellEngineHold(ResourceLocation spell, KeyMapping pressed) {
        this.spell = spell;
        this.pressed = pressed;
    }

    @Override
    public boolean tick() {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null) {
            return false;
        }
        caster = player;
        KeyMapping key = keyOf(mc);
        if (direct || key == null || SpellEngineSkills.bypassed(mc)) {
            letGo();
            direct = true;
            return tickDirect(player);
        }
        // another spell on the same key as the one of Hudscope would win
        for (SpellHotbar.Slot slot : SpellHotbar.INSTANCE.slots) {
            KeyMapping other = slot.getKeyBinding(mc.options);
            if (other != null && other != key && KeyStates.sameKey(other, pressed)) {
                other.setDown(false);
            }
        }
        if (key != target) {
            letGo();
            target = key;
        }
        target.setDown(true);
        return true;
    }

    private boolean tickDirect(LocalPlayer player) {
        ClientCastController controller = controller(player);
        SpellCast.Option option = option(controller);
        if (option == null) {
            // the weapon or the book is gone; Spell Engine would go on channelling
            cancel(controller);
            return false;
        }
        if (player.isUsingItem()) {
            return true;
        }
        ClientCastController.Reaction reaction = controller.keyHeld(option, did != Did.STOP, did != Did.START);
        switch (reaction.type()) {
            case STARTED -> {
                did = Did.START;
                if (!told && reaction.attempt() != null && reaction.attempt().isFail()) {
                    HudMessages.INSTANCE.castAttemptError(reaction.attempt());
                }
                told = true;
            }
            case STOPPED, RELEASED -> did = Did.STOP;
            case NONE -> { }
        }
        return true;
    }

    @Override
    public void stop() {
        letGo();
        LocalPlayer player = Minecraft.getInstance().player;
        if (caster != null && player != null && player != caster) {
            // the server would go on channelling in the other dimension
            player.connection.send(new ServerboundCustomPayloadPacket(new Packets.CastInput(spell, SpellCast.TargetSnapshot.EMPTY)));
            return;
        }
        if (!direct || player == null) {
            return;
        }
        ClientCastController controller = controller(player);
        SpellCast.Option option = option(controller);
        if (option != null) {
            controller.keyUp(option);
        } else {
            cancel(controller);
        }
    }

    private void letGo() {
        if (target != null) {
            KeyStates.release(target);
            target = null;
        }
    }

    private void cancel(ClientCastController controller) {
        SpellCast.Process process = controller.predictedProcess();
        if (process != null && process.id().equals(spell)) {
            controller.cancelSpellCast();
        }
    }

    /** The key Spell Engine has for the spell right now; null: none. */
    private KeyMapping keyOf(Minecraft mc) {
        for (SpellHotbar.Slot slot : SpellHotbar.INSTANCE.slots) {
            if (slot.castMode() != SpellCast.Mode.ITEM_USE && slot.spell() != null
                    && slot.spell().unwrapKey().map(ResourceKey::location).filter(spell::equals).isPresent()) {
                return slot.getKeyBinding(mc.options);
            }
        }
        return null;
    }

    private SpellCast.Option option(ClientCastController controller) {
        for (SpellCast.Option option : controller.displayOptions()) {
            if (option.id().equals(spell)) {
                return option;
            }
        }
        return null;
    }

    private static ClientCastController controller(LocalPlayer player) {
        return ((SpellCaster.Client) player).getCastController();
    }
}
