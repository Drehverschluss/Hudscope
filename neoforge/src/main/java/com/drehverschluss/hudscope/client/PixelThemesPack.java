package com.drehverschluss.hudscope.client;

import com.drehverschluss.hudscope.Constants;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackSource;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.AddPackFindersEvent;

/**
 * Built-in resource pack "Hudscope Pixel Themes" ({@code resourcepacks/hudscope_pixel_themes} in the jar): the pixel-art (1:1) versions of
 * the pictures that the built-in themes have in a higher resolution (belts, orb frames, shields, level medallions and their Cold Sweat
 * overlays). Its pictures have no {@code .png.mcmeta}, so they are drawn at scale 1: Minecraft reads the metadata of a picture only from its
 * own pack and the packs above it, never from the mod resources below.
 * <p>
 * Off by default and placed on top when switched on, like Programmer Art ({@code ClientPackSource}: not required, {@code Position.TOP},
 * not fixed), so it lies above the mod resources and packs of the player may still be moved above it. Pack id:
 * {@code mod/hudscope:resourcepacks/hudscope_pixel_themes}. Client only: the event comes with {@code CLIENT_RESOURCES} only on the client.
 */
public final class PixelThemesPack {
    /** Path of the pack in the jar. */
    public static final String PATH = "resourcepacks/hudscope_pixel_themes";

    private PixelThemesPack() {}

    public static void register(IEventBus modEventBus) {
        modEventBus.addListener(AddPackFindersEvent.class, event -> event.addPackFinders(
                ResourceLocation.fromNamespaceAndPath(Constants.MOD_ID, PATH), PackType.CLIENT_RESOURCES, Component.literal("Hudscope Pixel Themes"),
                PackSource.BUILT_IN, false, Pack.Position.TOP));
    }
}
